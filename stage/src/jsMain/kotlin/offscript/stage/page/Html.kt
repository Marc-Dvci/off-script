package offscript.stage.page

import kotlinx.browser.document
import org.w3c.dom.Element
import org.w3c.dom.HTMLElement

/** Makes an element with a class, puts it in this one and fills it in. */
internal fun Element.add(tag: String, name: String = "", text: String = "", fill: HTMLElement.() -> Unit = {}): HTMLElement {
    val made = document.createElement(tag) as HTMLElement
    if (name.isNotEmpty()) made.className = name
    if (text.isNotEmpty()) made.textContent = text
    appendChild(made)
    made.fill()
    return made
}

internal fun Element.empty() {
    textContent = ""
}

internal fun Element.svg(tag: String, vararg attributes: Pair<String, Any>): Element {
    val made = document.createElementNS("http://www.w3.org/2000/svg", tag)
    for ((name, value) in attributes) made.setAttribute(name, value.toString())
    appendChild(made)
    return made
}

/** 3420 as 3,420. */
internal fun Int.grouped(): String = toString().reversed().chunked(3).joinToString(",").reversed()

internal fun ordinal(n: Int): String {
    val end = if (n % 100 in 11..13) {
        "th"
    } else {
        when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    }
    return "$n$end"
}
