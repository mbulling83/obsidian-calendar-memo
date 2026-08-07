package com.boxmemo.app.widget

/**
 * `[[wiki link]]` / `[[target|alias]]` spans in a meeting title, so the brackets
 * can be dropped from the widget's plain-text rows.
 */
private val WIKI_LINK = Regex("""\[\[([^\]]+)]]""")

/**
 * Strips Obsidian wiki-link brackets, keeping the visible text: `[[Person]]`
 * becomes `Person` and `[[note|Alias]]` becomes `Alias` — the same text the
 * in-app renderer shows (see `memo/renderInlineMarkdown`), but as a plain
 * [String], since `RemoteViews` can't take a Compose `AnnotatedString`.
 * Anything unmatched passes through verbatim.
 */
fun stripWikiLinks(text: String): String =
    WIKI_LINK.replace(text) { it.groupValues[1].substringAfter('|') }
