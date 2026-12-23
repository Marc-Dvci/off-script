package offscript.core

/** What [Experience] learned. Written by training/train.py. */
internal object ExperienceNumbers {
    const val UNITS = 32

    const val SEEN =
        "gIdriAgJkjkgfwd8gWe0ghc5eZhBeRgahNfIfbgkhRd9fKY+hohhf-iWc+bYiXgMiudAgugveNcaf3gGiBbZe7gfe3hjgYgsgkit" +
            "eicBgvgsjOg0g+hZkNc7gmgIZ9gTfNd0gUfGgnhAeshjeveVggcxf4gTeqhMdZdrfjgKediGfaekgLfsfugTeOive2f8hLfajQgy" +
            "dTdDgGh4gKfGdjj5hojOiGgdfAg2iqgXfkgvi+cEcPgaeSdVhgjIifcRgFd9iNgscngiiIhOc6jhd4hygafBdtg3b7dzeTkngVgC" +
            "byhed6bWfYi5c2fDgtgJgCiMiHhaeThHfZe0g5f8iUhBiGhEgHe5hUeyhghTgYeEf5hedefieadKgFfAh2elhViGdngndMaMgthP" +
            "gPhkiffQhRcxg+fwiafaZ2hUfrg2d8kNiGfUhkfShpgFaTh-dgiscvf-kliCgegRcFhUhRcgf8elh3iRhWfRije1dydzhdchfbhv" +
            "gAeIgPiKcYgjgffJdke8gzephbgJgOhderhRebfDf9f4h-inelf7ikfng3f6grg2hGhPhrfYfChugWgaf0gBdaa0fkhIhbilfEiA" +
            "e8fAgkhkidiMhigvfCfQiFgZetf+hRdkgZfye6fwgrfAhohtf4d4iMf9cfiXdjiPeHeOfzhshcf0f4fTfXg0e3h+fXe9eaeiedf3" +
            "eueafVhJfcgLfcfxgXgVgChzf3fAfJfVf+gJgEgsfTfhgefggIgXfhemfqgTfvf+fuf+ggiPhnhzg+hrfxghfjgPh7iagMf0etgZ" +
            "dLeXcEh3gShhgGiPiUeMelfpged8gHd4ftgEhegbg9gIg5hzeuc7f9gufRemgvg3cCgoeYeKdQfig2drbhh0gyd2gffweahRgXfi" +
            "gFgJfnfAfzfvgWfJfZfcf2e+eefRfufTgNfmgQfvf8gbhjh1gPgjfhhNfVgRh1fSfCflhkjChkf7g8dnfwcXgFggf+gSjKfKiHf8" +
            "hHfueWcTfYiHgmigfogPgSgggvfdcqhbfrgHgwgKfzcueqcZiFhVfihfhbgnf+higeevgtfChwdOfygUgjgKfffUgLfsfigKf+gz" +
            "gjfpfVe+hDf8gnhBgggMf+gMfpf9hAgLgSfjeXgrfrfpfcf+gUf2"

    const val KEPT =
        "fghNdteyfOf+hGgqghgbhrgfgJgnghfee0f3d+hZdkgocedgfghHf2gffWgUeaedglhLhjhmkMf4g2f5hRijdhjNhNfAeYhVgXhd" +
            "gEg8fweNe0bziviuf4jpjneRcdgOidfihVf0fKe6gbgqgffuhFefgBf+g8f1fbfwfCgDg0hBfpgHfpfif4fTe-gsg+fNfYgDfcfe" +
            "hdhqfPfojLeyhrhkfCgBfxfViSh2fqgRfIhEfzhUf9gdd6f9fZgsguf-esh1gOfEeyeJesdeiKglgycqhVgNeMfNdZc8iBfvjHgE" +
            "ehfyfYg5gggVflhUgLfxgXhBeXg8imiDfzfxgve8ghhKfmffgCfVgFhff2hsfUf6fNfdhIgvgFiKe2gjfXf9gYgVg+giehe3hLfx" +
            "iPe2hDgfgMfcexfuhKfKezgPe6fNh0f6hBfrfrghgAeZdqfWfOiRe2gUhAdujShmgkhSd9e3jihegFhqhmdEhfhHfThof4fyf0iL" +
            "gKiMdxh9gYgWf5e-hOgKgtf2flgEhYghfBhGgug+gVgBf4htfhfkf+gAfmeiflfafig8ftgPfOfde7eWfSgKicgVfVgWiEgFfOg8" +
            "gjhEgAfPgyiChvgbeZgkgVggfJgcenfzgggugVf1fSgIg0eyeNg4c+bagAgvivgkgTfDe7eCfigSeigjgfeleugdezfxenh1icdD" +
            "fXfCgogHeJhLhFgzfwfagrfkgsgpfbgggVfAf2gJf7f4e2fjezgIhegCgLfogDgWe9fheUezexgVhZgAfkemfJgOg-ghgdf0fxfT" +
            "h5ikhwgXfse6f4g9eqfXgcfMfwgRgSgxeAd+f9dngghlepepeLhkitgxesfAhqeIhzdEeteuhcfzeriLeKc4fnhAcegAk1f5eGhj" +
            "fgfmfvgxf3gDe9fie7gNfZfofEgdfzfQhJfne4f4fMerf5gCguf+gifbgNglhXiIesgbf6hPemg9fafyhng+fBfvfZfTfpg0hYdu" +
            "ftfMfMgsehf-f3hBgkf8iQgTgNfTephad-gFgfgvbZg1hqfSjPgigLfwhXfOfdfghufKgEbqdwhAg2hweZdbd1fTfhhgfkgfgmg+" +
            "fhhaf9gYfghLgVgdf9gWezf7fIgNe7fygQeEhXgDf3f3fOfHgVgKfuhBhHgPgvg0gmd-ftgnf-htgZgAhlfkf7iGhNgBggfMdbgq" +
            "e5f6iDgOgVgfgjgjdkfJhKdsf0d0fTebgQh9fpfdh9ebdbcdezfWhMfDfMc3ccfffheXfphMdwf9eKfXg2fwgkfsgihMhWf5g2gC" +
            "g1e2eofOhTf0fpdxgThae2fLgWfbgUgwhOfeghfxgSg6hrjQgUe9e4fugwgreQfQeoiLghf2fphTfUf7g3eaktgmgzgCfRgGiBio" +
            "gVf9gigIjgeMdagUfDediMjCgNh9duf5jEiAiGgwc-h8hjeniYhFiGgQfqiShIedhxdjdSfNfqhPfjfye6g9f5ibgKeugqfhgofg" +
            "flg9hVfagsgXf0f8f5fQg3fGf-gkgiejhwf+gkeFhTgOhtg-gafehOfchSgrhCeOfjfqgWe9iMd-f1gQgBcbfyggdpeOdyiwh-gp" +
            "exgfgHd4jUdfhCeufIjTd4d6hHiYb1fkg+gXeRfzjWdqcuiOffe9hEejhOeDhogvgkhSfygbgagSgmgve8fRgHepffgPgZe8gjfc" +
            "g-fbhHggeygifGgSf0f4eYe-f0hAgAhIetf-e5hJgjgjhkeef-gfhch+glgCgQfngGfgdkhGf8g5gnhEgQethWhAeRhveuhDioiR" +
            "j9j-hWdFdlczewfDeOgzepfmhffgfpiXhHdneneqgxfshgeNghjlgRgWgRfzhJf8grgpf5fNede7g+e7f6gLgEgMfPgqfdhPfTfy" +
            "gvipfHgbgxfKfkg6fggJfYgZhKgXf2gYgMg3e-g0gCiEedfmgaeBfcjUgcg2enfsdrfBeqhHgLfDgPfrgycIfTf-fWfldig2dNfW" +
            "dmgshwidiad-fwhTf3eWgqf9gXhae7bVdGbQdQiVdfgOfxeCf4hvgxg2fwfxgnf9gPfqepheeue2fzf+fvfGfmgrgAgBgWd5gBfz" +
            "gHfreXfOfegleofcc+gbhxg8fRgPgpf3eRfzgwgHfJfdhqfdgGf8eGhZeNgigdgDe6f0gOgbdifRe5egiFfbiCgrfQemichdfofu" +
            "fOg2gJfJfVhhhcgajleVe5huhmezgIdYhSiPgZgHgSf9fSf6hlgJf7f-fWfohAgBf1fSgUfDdMgleggKgLfugxgvfVhrfmgOfvgc" +
            "gaffg5hWfjfzf+gBgjgpgLf3gQeCf-fYe8gqgUemejgmfTgMhAd0f8eXeOfxfRfxfXdMg1f9fYiafFe4hjh+eugogRegiagSg5iQ" +
            "f+fSf5gYgAhMiqgVdvfOhrfEeSgefIhpfggRf0f7g4fNfyg3g4gUfZhUhCfffrffgnhefmf1gWgZgdeHfugYelgEgFf0ehfcgFgI" +
            "hRgTfrgdfaf7eyfRg4e9eFgvecgFf1gbhYeAfRhSiTgugugHf7fWeyiOg-f4fdhggcencBh3fCeqgvgueagmfOd3f4gsfWimfEiI" +
            "hJgteghUfigGfOc9ijfDg4eghHgmc4grfceTe5gpglf0ehftgNf8f3gwf8gofPgjewfefVghfse+gOfufDgAfhf6exhCclgWfZfs" +
            "hMghgzfwgPg8h-hKf5fKfQixf+hsd7gxejfqfhgXfifcglgIdKffd-hbgqh-hBkfetbafXg-hDiLixe5gTfAg4fkdYhJfpgIdbgs" +
            "cjfJi4jffsgIiCh7gceLfmgXfJgVg+fKgTgDgZfNgIfRg9fofVgQfaewfqgKhVfyhzgJfdhafmgIe4frf3gTgLfjfEhbgAedezg6" +
            "flfmf0fifRfsemgZgaefh0f7gAflghhJgdfYgBfkf8g8eLg1g7bafBdzeidOgdhCfYePhQeseKe9fbfshtdqhmf-ekg5gdg5dVfN" +
            "gNg-gJcgf9gJe2fSfJflfVf+gMfWfxgef7gweyhXgsgvfrfbg8gvfSfOesgrghfKfLgDgHg8ghhRflfkfZgdg9g3faf0ffihhegr" +
            "gIgWh5iPgMgfehgYf9gAfVgGgafQgEgeeQfKfKdzipgHgdfKg3ddjlhgeae+ekguglfed9gvknhghQhXhEfViefueqc3i4jtbZeX" +
            "jPf7gbgLhmgKf9f4eXf4gceffTe3gefxd3ezfIhdgShChHhsexgYfOibfggegKfOfEeRd+gbgVfef5g9f7gfekfefQgSgMhCf4gN" +
            "gXdeeXfqd6dagnfegdeyfPf5glhpgddSgVevgSfgg8fEg5gPfUg5f7gmeSe1eqgCeUh9jqhrfqhogHfzhueThBf7iof-g9gxhAfB" +
            "g6g6gBgedefifwevf2ezgWgJfqeWgXgDhzhbhUfceehmg0gNe4fWiVgkgigbgKe5hYfCecf1hmgZirfngweTfrfRgse1ehgEhAfs" +
            "e1gJf4eEd8iFgpd4hMdveqhnc-gZecfyehfqjPgFimdriwjmf6fpe7eWgodmfEgEhveldxg1iNifdvemeFiEfAg-efg3iIgufshg" +
            "hVgcfsgfgNfShLfUgEgRgQgsfLggg2fDhoetfNhMeyf7fEffekfKfwfoiyhYf2dlhKhQfgiygAfphHebg1jvg+hBfaf3dahogWgI" +
            "gEf4f6fteBhDcFhKh8dFhbgSereTdeg8ile6fSfIdBfvhCeVf8dwhUeLeBf+ergMe5hbfme2g2dxfohXfigZgHgDhHgwhlfZhSfz" +
            "fTf3gNf6fngNf5gLfZgMfOgGgQgOg1fzgEf2fff4fzgEeXfxeWe+gIhhf4gRgxfxhPg2gCgVgvguezgLf6gHe5fDgVfcgdfHgFfh" +
            "eTfrhqeLg7ilg1f6hogKezgnd0exfHfshdgPdYg8hQihiMi+g-fGf6exhodDhghKd6ghg5gTgcf7gygtf3f4eogZhbgYgff8f-gU" +
            "gBeUg+f8hzfshcgUfKgEfJg2fagnhvgBg0hIhbePfIhDfygBdqgLh4gUdaeLfxgie4gcfdd+jYfKfIhIdmgmiziPfcg7jBg8jvfL" +
            "cBdYd4dOhCjskfg2dBjggafwgxf1fYhpirc0fbeQgVhJilkXftjVd6cQdMf3gRhChGfndyfJfggUf9gJe1gTfjgSf+gsfxfTfnft" +
            "e7gFfgecgFd2gNdkgIewg8g9hHhhfQfcemfbf-gleYfwg8ezgafmfSguf4fEebhDgeerfBfFgVeehZgHfxfqe8ebiCe8grihire8" +
            "jWiUfaeYejfTf6hZhtg2htePgRgCfQg1iJgTgPhIjXgDdGiIf0iugBfpimfSfQf2f8gVfbgkf0ghg2fJfZfNfhfJgigGgEgSh0fc" +
            "f4glfmgngmfXgkfderfEgSgfgcfVfyfbgvhhflfvhrhmgrfZfPg0gwffeBf8f-gkiQgFgXgve6hRfOfsegkUgyf3iNhDebe5hMfX" +
            "ehg2dzfFgbe5gFhGiUguhsfLf1fQigfQdugDkNj5fHdUhFgFfrgofRe1fKfYgAfnf9fsfmgCf4gmfkftfEfsggf+f5iMesfYgdfm" +
            "f4gqfpfggAfFfogHf0hcgHghfYeQgagsf-gqhFfxfieCfHfgiWfPgHg0f-fqgciqg6e-i3h3gXedeqgMeGgLg3gviPg5i0g6g+jB" +
            "exexeFgleLfngJgZfmiVfjfojAfvfobYf0kSgsghgRfif7hmgdgAeGgHh7fJgNfVfcgphxe+iLgIfLgMg-gyg1fugugZgDgJh1fw" +
            "dee2eCf9iafVfjedfsgxfofVhTeKhFf3hOgTgPheekf0cUiDgufSgLf9fFffexf1fKfZh4dwgIgxeffWhogWg+e6eEfGgOeGgvfv" +
            "hBgUdwdTgVhLhQd8dJf7e8hZh2e+fNgWgcfqgAfAgugngQg+gIfIf6f-gEgUfrfHgPf3fVfugygpfNgBgUfUgYg2e7gCeYe6fXf6" +
            "gefggIeHgKhIeVgohif5hffthOg4hEiRg9fnduiBf0hGiDidf5f0f2ioendvfddBg0fGfUdOhEg5g9fVfrfdeYcpfad8i7dEgAdy" +
            "eAf4g9gDdce7dxhEfheif1gwf9gXf4g7gNfyfLf1grgofwgNfwgrf8fmgNhDfmfogIgYgGgJg1e7grgchdgUggfieLfie+c6fXf1" +
            "gzguhIicg7gYfof4fLgrfeffgJfue-gle9f7fefDf6fwdIf4gSfcdJgzi8hdhEg8d1iwg-flfAhfijfae7hPdcf9iCj3higXeqhI" +
            "hthwiSdTjghifPhRfBfje-h7fMiKf-f3fxengVgmfhfEhYeGibdGhYg3f5fEhUfHfkfvhCecghergOfigSg7fyghgffkgYfjf3fk" +
            "g7iPiNgNh6gTfUhVfNgKgSfOfogIh2fqiIgChZfwhzdqgNhldXg3hafOe2hHergmfOhtf+fqddgNighzfwi7fMhPend9iHdfecf+" +
            "hFhLgxgagbfKhvgvg8fveVfbhXfCfrgKf3fZgmeNgjhfhSfxiufRgeg-frf0glfkjZfke5hRhqfwfUe9gvf7cggietfQenfTgrfu" +
            "dleohYd-iAfPfjfTfGf7f5hVd+hoighCiSfbgceherh4ePfSgke5hDjSgfeFeueiiZhXgJgufbcZfNeEiRfJdQhphwfmgCeefpgq" +
            "gVgWefebgmgCfdglfmfPf4gvgKg9gme7gyfbeof1erhBgFfThFdygrgnfegpfWhlcof4eTgXfTgCfwgWhTgxf2gBfKfvcohmfcfE" +
            "e7gje0gJhCeshVgjfvgHdqfVhVf+gthrfye-fAhZfMjqiah0jchGiTiNgAeohziniHjHfdb-fUgWe0iHfPgleGfThRh4fsfJf1fv" +
            "fzguiAgSfVhOgae9fOf9hOhjfqfpgAgngxdIg7fagpfmhIfCfmf8fCfTerfpgXfAgsf8fShBeahQh7fNh2gyhBgbfyizhbgbd3hQ" +
            "fXhSiFgthPdfePhwghdZfnfxhUfwgkeZe3hKhQfsgAgkekdxeyfVjQdzd5dOhjeLgSf8fUe3d6hPdbfFfogSgwgof5g5gcgBe7f2" +
            "hxgRfvgrgKhWf-frhwhpgEgAgVgTgchJhhedgcgFhbha"

    const val SEEN_BIAS =
        "hkg8f+ghgKexgLgSg+f-f+fkfef6fygfgYf8fOgpf6fPgTfcgzgFfifvgegAfGfagVfOfLhzfvf9h3hAdIfTeAe+f-fpf3iVfjf4" +
            "e7fzeFgFf6fRfDeuf1eUfSfsdhf7fzfqf+gYfigFfigbfjgWgffkgAfkgQf1gFf9fifpghgHgofpfufmf+figRgEfWf+"

    const val KEPT_BIAS =
        "gqgJgwgif3fYgxgShBfNgRf6fqgOgEhDgCfzfwhDgbfOgJe5gVgJfqgFgLfofXfahAeTfdhCfcf6iRh7d0fAe2fFfdfxf4iCfHgP" +
            "fgfveigBf-eWd7ftfXeUfVe2d+fZgOfkhOfff5gggnftgffuffgIgTgIgIf-gIfUgZf0hKf1gSf6gPffgFgMgafJgRgo"

    const val ANSWER =
        "fZgegZhSfJfId7fOh7fXhqeld1hRhac5hRice7fChXghe-fFfGhJfmdmiSg5f9iOdGgfgyd0hhgleIf9iceYeggnhIgge1fxiPdN" +
            "hAg8ibdZhVdAhne5gkhGe6g1gxiXd+fBgzf-g4eZfsiufHi2eVfJfAgYhGePhddggdhsgNhfeHe0hreKdrg7hphLdUiE"

    const val ANSWER_BIAS =
        "frgBfv"
}
