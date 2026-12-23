"""Trains the reader's experience on people who played against a program that was reading them.

The data is experiment 2 of Brockbank and Vul, "Repeated rock, paper, scissors play reveals limits in adaptive sequential
behavior" (Cognitive Psychology, 2024), released under CC0. In it, 192 people played 300 rounds each against programs that
predicted their next throw and played the one that beats it. Each throw becomes a mark. The throw the program expected
becomes the place where the light landed.

    pip install -r requirements.txt
    python train.py            # trains, and writes Experience.kt's numbers and the reader's settings
    python train.py --check    # the same recipe on three quarters of the people, tried on the last quarter, four times

Marks are shuffled during training, so nothing about rock, paper or scissors can be learned, only the shape of habits.
"""
import argparse
import itertools
import os
import urllib.request
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
import torch
from torch.nn import functional as F

HERE = Path(__file__).parent
CACHE = Path(os.environ.get("OFF_SCRIPT_DATA", HERE / ".data"))
SOURCE = "https://raw.githubusercontent.com/erik-brockbank/rps-bot-manuscript-public/6ea56960b7b228700cec3affcc4eadaf788f73e6/data/rps_v3_data.RData"
KOTLIN = HERE.parent / "core/src/commonMain/kotlin/offscript/core/ExperienceNumbers.kt"

MOVES = 50  # about one run
UNITS = 32
SHUFFLES = torch.tensor(list(itertools.permutations(range(3))))
SCRIPTED = 0.4  # scripted players for every person, so that a plain pattern is still caught
STEPS, MIX_STEPS = 1700, 45

# The nine observers: name, whether the answer is a step from the last mark, situations, and whose opinion it starts from.
OBSERVERS = [
    ("stays", True, 1, None), ("step after step", True, 3, None), ("after the light", True, 3, None),
    ("favourite", False, 1, None), ("after one move", False, 3, 3), ("after two moves", False, 9, 4),
    ("after three moves", False, 27, 5), ("where the light was", False, 3, None),
]  # and the echo


# ---- People and scripted players -------------------------------------------------------------------------------------

def people():
    """Moves and lights of every person, 300 each, and the program each one played against."""
    CACHE.mkdir(exist_ok=True)
    ready = CACHE / "people.npz"
    if not ready.exists():
        import pyreadr
        raw = CACHE / "rps_v3_data.RData"
        if not raw.exists():
            urllib.request.urlretrieve(SOURCE, raw)
        table = pyreadr.read_r(str(raw))["bot_data"]
        throws = {"rock": 0, "paper": 1, "scissors": 2}
        table = table.assign(throw=table.player_move.astype(str).map(throws)).dropna(subset=["throw"])
        moves, lights, against = [], [], []
        for _, game in table.sort_values("round_index").groupby("game_id", sort=True):
            mine = game[game.is_bot == 0].set_index("round_index").throw
            theirs = game[game.is_bot == 1].set_index("round_index").throw
            both = mine.index.intersection(theirs.index)
            moves.append(np.pad(mine[both].to_numpy(int), (0, 300 - len(both)), constant_values=-1))
            # The program throws what beats its guess, so its guess is one back.
            lights.append(np.pad((theirs[both].to_numpy(int) + 2) % 3, (0, 300 - len(both)), constant_values=-1))
            against.append(str(game.bot_strategy.iloc[0]))
        np.savez(ready, moves=moves, lights=lights, against=against)
    data = np.load(ready)
    return data["moves"], data["lights"], data["against"]


def pieces(moves, lights, who, start=0, end=300):
    """Cuts each person's game into runs of [MOVES], every one read from nothing."""
    m = np.concatenate([moves[who, a:a + MOVES] for a in range(start, end, MOVES)])
    light = np.concatenate([lights[who, a:a + MOVES] for a in range(start, end, MOVES)])
    whole = (m >= 0).all(1)
    return m[whole], light[whole]


def scripted(n, seed):
    """Players with one habit each, followed half to nearly all of the time. Some change it on the way."""
    rng = np.random.default_rng(seed)
    moves, lights = np.zeros((n, MOVES), int), rng.integers(0, 3, (n, MOVES))
    kind, share, turn = rng.integers(0, 10, n), rng.uniform(.5, .95, n), rng.integers(20, 200, n)
    pattern, length, seen, each = rng.integers(0, 3, (n, 6)), rng.integers(3, 7, n), np.zeros((n, 3, 3)), np.arange(n)
    for t in range(MOVES):
        last = moves[:, t - 1] if t else rng.integers(0, 3, n)
        before = moves[:, t - 2] if t > 1 else rng.integers(0, 3, n)
        light = lights[:, t - 1] if t else last
        away = (last + 1 + rng.integers(0, 2, n)) % 3
        k = np.where(t < turn, kind, (kind + 3) % 10)
        habit = np.select(
            [k == i for i in range(9)],
            [
                (last + 1) % 3, (last + 2) % 3, before, light, pattern[each, t % length], pattern[each, 0],
                (light + 1 + rng.integers(0, 2, n)) % 3,
                (seen[each, last] + rng.random((n, 3)) * .1).argmin(1),  # the opposite of their own habit
                np.where(light == last, away, last),
            ],
            away,
        )
        moves[:, t] = np.where(rng.random(n) < share, habit, rng.integers(0, 3, n))
        seen[each, last] *= .9
        seen[each, last, moves[:, t]] += t > 0
    return moves, lights


# ---- The network -----------------------------------------------------------------------------------------------------

class Network(torch.nn.Module):
    def __init__(self):
        super().__init__()
        self.memory = torch.nn.GRU(6, UNITS, batch_first=True)
        self.answer = torch.nn.Linear(UNITS, 3)

    def forward(self, moves, lights):
        seen = torch.cat([F.one_hot(moves, 3), F.one_hot(lights, 3)], 2).to(self.answer.weight.dtype)
        before = torch.cat([torch.zeros_like(seen[:, :1]), seen[:, :-1]], 1)
        return self.answer(self.memory(before)[0])

    def opinion(self, moves, lights):
        """The mean over the six ways of naming the marks, so that left, middle and right are treated alike."""
        moves, lights = torch.tensor(moves), torch.tensor(lights)
        with torch.no_grad():
            return sum(self(s[moves], s[lights]).softmax(2)[:, :, s] for s in SHUFFLES) / len(SHUFFLES)


def train_network(who, seed, threads=1):
    torch.set_num_threads(threads)
    torch.manual_seed(seed)
    moves, lights, _ = people()
    m, light = pieces(moves, lights, who)
    extra = scripted(int(len(m) * SCRIPTED), seed)
    m, light = torch.tensor(np.concatenate([m, extra[0]])), torch.tensor(np.concatenate([light, extra[1]]))
    network = Network()
    optimizer = torch.optim.AdamW(network.parameters(), 4e-3, weight_decay=.05)
    for step in range(STEPS):
        for group in optimizer.param_groups:
            group["lr"] = 4e-3 * max(.05, 1 - step / STEPS)
        batch, names = torch.randint(len(m), (128,)), SHUFFLES[torch.randint(6, (128,))]
        a, b = names.gather(1, m[batch]), names.gather(1, light[batch])
        optimizer.zero_grad()
        F.cross_entropy(network(a, b).transpose(1, 2), a).backward()
        optimizer.step()
    with torch.no_grad():  # as they are written into the game
        for weight in network.parameters():
            weight.copy_((weight * 256).round().clamp(-2048, 2047) / 256)
    return network.double()


# ---- The nine observers and their weights ----------------------------------------------------------------------------

def situations(m, light):
    """What each observer looks at before every move, or -1 when it has nothing to go on yet."""
    def ago(x, k):
        out = np.full_like(x, -1)
        out[:, k:] = x[:, :-k]
        return out
    m1, m2, m3, lit = ago(m, 1), ago(m, 2), ago(m, 3), ago(light, 1)
    keys = [
        np.where(m1 >= 0, 0, -1), np.where(m2 >= 0, (m1 - m2) % 3, -1), np.where(m1 >= 0, (lit - m1) % 3, -1), np.zeros_like(m),
        m1, np.where(m2 >= 0, m1 + 3 * m2, -1), np.where(m3 >= 0, m1 + 3 * m2 + 9 * m3, -1), lit,
    ]
    return torch.tensor(np.stack(keys, 2))


def echoes(m, longest=8):
    """The last time the recent moves came in this order: how many matched, and what followed."""
    length, follower = np.zeros(m.shape, int), np.full(m.shape, -1)
    for b, x in enumerate(m):
        for t in range(2, m.shape[1]):
            for end in range(t - 2, -1, -1):
                n = 0
                while n <= end and n < longest and x[end - n] == x[t - 1 - n]:
                    n += 1
                if n > length[b, t]:
                    length[b, t], follower[b, t] = n, x[end + 1]
    return torch.tensor(length), torch.tensor(follower)


class Mix(torch.nn.Module):
    """Every setting of the reader outside the network, in a form that can be fitted."""

    def __init__(self):
        super().__init__()
        n = len(OBSERVERS)
        start = {
            "memory": torch.full((n,), 2.5), "prior": torch.full((n,), .7), "rate": torch.tensor([.1, .05, .1]).log(),
            "weight": torch.tensor([.12] * (n + 1) + [.8]).log(), "echo": torch.tensor([-1., -.7, -.4, -.1, .1, .2, .2]), "people": torch.zeros(6),
        }
        for name, value in start.items():
            setattr(self, name, torch.nn.Parameter(value.double()))
        self.start = {name: value.double() for name, value in start.items()}

    def settings(self):
        zero = torch.zeros((), dtype=torch.float64)
        a, b, c, d, e, f = self.people

        def row(*x):
            return torch.stack(x).softmax(0)
        on = row(b, c, zero)
        first = [
            row(d, zero, zero)[None],
            torch.stack([row(a, zero, zero), on, on[[0, 2, 1]]]),
            torch.stack([row(e, zero, zero), row(f, zero, zero), row(f, zero, zero)]),
        ]
        return {
            "memory": self.memory.sigmoid(), "prior": self.prior.exp(), "rate": self.rate.exp(), "weight": self.weight.exp(),
            "echo": torch.cat([torch.zeros(2, dtype=torch.float64), self.echo.sigmoid()]), "first": first,
        }

    def distance(self):
        return sum(((value - self.start[name]) ** 2).sum() for name, value in self.named_parameters())


def rounded(settings):
    return {k: [x.detach().mul(1000).round() / 1000 for x in v] if k == "first" else v.detach().mul(1000).round() / 1000 for k, v in settings.items()}


def read(m, light, network, s, prepared=None):
    """The reader's chances before every move, exactly as Reader.kt works them out."""
    keys, (length, follower) = prepared or (situations(m, light), echoes(m))
    m, marks, n = torch.tensor(m), torch.arange(3), len(OBSERVERS)
    people_, moves = m.shape
    relative = torch.tensor([o[1] for o in OBSERVERS])
    start = torch.full((n, 28, 3), 1 / 3, dtype=torch.float64)
    start = torch.stack([torch.cat([s["first"][i], start[i, len(s["first"][i]):]]) if i < 3 else start[i] for i in range(n)])
    counts = torch.zeros(people_, n, 28, 3, dtype=torch.float64)
    weights, one_hot, out = s["weight"].expand(people_, -1), F.one_hot(m, 3).double(), []
    rows, columns, uniform = torch.arange(people_)[:, None], torch.arange(n)[None], torch.full((people_, 3), 1 / 3, dtype=torch.float64)
    for t in range(moves):
        last = m[:, t - 1] if t else torch.zeros(people_, dtype=torch.long)
        steps = ((marks[None] - last[:, None]) % 3)[:, None].expand(people_, n, 3)
        order = torch.where(relative[None, :, None], steps, marks[None, None].expand(people_, n, 3))
        known, key = keys[:, t] >= 0, torch.where(keys[:, t] >= 0, keys[:, t], 27)
        raw = counts[rows, columns, key]
        slot, base = raw.gather(2, order), start[columns, key].gather(2, order)
        opinions = []
        for i, (_, _, _, parent) in enumerate(OBSERVERS):
            b = base[:, i] if parent is None else opinions[parent]
            opinions.append(torch.where(known[:, i, None], (slot[:, i] + s["prior"][i] * b) / (slot[:, i].sum(1, keepdim=True) + s["prior"][i]), uniform if parent is None else b))
        strength = s["echo"][length[:, t].clamp(max=8)][:, None]
        opinions.append((1 - strength) / 3 + strength * F.one_hot(follower[:, t].clamp(min=0), 3))
        opinions.append(network[:, t])
        logs = torch.stack(opinions, 1).log()
        mixed = (weights[:, :, None] * logs).sum(1).softmax(1) * .97 + .01
        out.append(mixed)
        rate = s["rate"][1] + (s["rate"][0] - s["rate"][1]) / (1 + t * s["rate"][2])
        weights = (weights + rate * (logs * (one_hot[:, t] - mixed)[:, None]).sum(2)).clamp(0, 4)
        answer = torch.where(relative[None, :, None], one_hot[:, t].gather(1, (marks[None] + last[:, None]) % 3)[:, None], one_hot[:, t][:, None])
        counts = counts.index_put((rows, columns, key), torch.where(known[:, :, None], raw * s["memory"][None, :, None] + answer, raw))
    return torch.stack(out, 1)


def fit_mix(m, light, opinion, network, seed, threads=1):
    """[opinion] must come from networks that never met these people."""
    torch.set_num_threads(threads)
    players = [(m, light, opinion)] + [(*p, network.opinion(*p)) for p in [scripted(150, seed + 100)]]
    ready = [(a, b, c, (situations(a, b), echoes(a)), torch.tensor(a)[:, :, None]) for a, b, c in players]
    mix = Mix()
    optimizer = torch.optim.Adam(mix.parameters(), .09)
    for step in range(MIX_STEPS):
        for group in optimizer.param_groups:
            group["lr"] = .09 * (1 - .8 * step / MIX_STEPS)
        optimizer.zero_grad()
        settings = mix.settings()
        real, script = (-read(a, b, c, settings, p).gather(2, y).log().mean() for a, b, c, p, y in ready)
        (.55 * real + .45 * script + 3e-4 * mix.distance()).backward()
        optimizer.step()
    return rounded(mix.settings())


# ---- The recipe ------------------------------------------------------------------------------------------------------

def quarters(against, seed=5):
    """Four groups of people, each with its share of every program."""
    rng, group = np.random.default_rng(seed), np.empty(len(against), int)
    for name in np.unique(against):
        who = rng.permutation(np.where(against == name)[0])
        group[who] = np.arange(len(who)) % 4
    return group


def recipe(pool, who, seed):
    """Networks on three quarters of [who] give their opinion of the fourth, so the weights are fitted on people no network has met."""
    moves, lights, against = people()
    m, light, group = moves[who, :MOVES], lights[who, :MOVES], quarters(against[who], seed)
    whole = pool.submit(train_network, who, seed)
    parts = [pool.submit(train_network, who[group != k], seed + 1 + k) for k in range(4)]
    opinion = torch.zeros(len(who), MOVES, 3, dtype=torch.float64)
    for k, part in enumerate(parts):
        opinion[group == k] = part.result().opinion(m[group == k], light[group == k])
    return whole.result(), fit_mix(m, light, opinion, whole.result(), seed, threads=4)


def report(name, chances, m):
    top, sure = chances.argmax(2).numpy(), chances.max(2).values.numpy()
    hit = top == m
    rates, late = hit.mean(1), hit[:, 28:].mean(1)
    print(f"{name}: {len(m)} people, {MOVES} moves each")
    for label, x in (("all moves", rates), ("from move 29, as in act two", late)):
        print(f"  written correctly, {label}: {x.mean():.1%}, 95% range {x.mean() - 1.96 * x.std(ddof=1) / len(x) ** .5:.1%} to {x.mean() + 1.96 * x.std(ddof=1) / len(x) ** .5:.1%}")
    for bar in (.40, .42, .44, .46, .48, .50):
        print(f"  at least {bar:.0%} sure in act one: {(sure[:, :28] >= bar).mean():.0%} of lines, {hit[:, :28][sure[:, :28] >= bar].mean():.0%} of them right")


LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+-"


def write_kotlin(network, path=KOTLIN):
    """Two letters a number, in steps of 1/256, which both platforms hold exactly."""
    def text(x):
        # Column by column, the order in which the game adds them up.
        whole = [int(v) for v in (x.detach().T.flatten() * 256).round().add(2048)]
        letters = "".join(LETTERS[v // 64] + LETTERS[v % 64] for v in whole)
        rows = [letters[i:i + 100] for i in range(0, len(letters), 100)]
        return " +\n".join(f'        "{row}"' for row in rows)
    w = dict(network.named_parameters())
    names = {"SEEN": "memory.weight_ih_l0", "KEPT": "memory.weight_hh_l0", "SEEN_BIAS": "memory.bias_ih_l0", "KEPT_BIAS": "memory.bias_hh_l0", "ANSWER": "answer.weight", "ANSWER_BIAS": "answer.bias"}
    body = "\n\n".join(f"    const val {name} =\n{text(w[key])}" for name, key in names.items())
    path.write_text(f"package offscript.core\n\n/** What [Experience] learned. Written by training/train.py. */\ninternal object ExperienceNumbers {{\n    const val UNITS = {UNITS}\n\n{body}\n}}\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--quarter", type=int, choices=range(4))
    options = parser.parse_args()
    moves, lights, against = people()
    everyone = np.arange(len(moves))
    with ProcessPoolExecutor(5) as pool:
        if options.check or options.quarter is not None:
            group, chances = quarters(against), torch.zeros(len(moves), MOVES, 3, dtype=torch.float64)
            tried = range(4) if options.quarter is None else [options.quarter]
            for k in tried:
                network, settings = recipe(pool, everyone[group != k], 30 + 10 * k)
                m, light = moves[group == k, :MOVES], lights[group == k, :MOVES]
                chances[group == k] = read(m, light, network.opinion(m, light), settings)
            mine = np.isin(group, list(tried))
            np.savez(CACHE / f"check-{'all' if options.quarter is None else options.quarter}.npz", chances=chances[mine], moves=moves[mine, :MOVES])
            report("People the recipe never met", chances[mine], moves[mine, :MOVES])
        else:
            network, settings = recipe(pool, everyone, 11)
            write_kotlin(network)
            torch.save({"network": network.state_dict(), "settings": settings}, CACHE / "reader.pt")
            for name, value in settings.items():
                print(name, [x.tolist() for x in value] if name == "first" else value.tolist())
