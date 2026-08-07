package com.boxmemo.app.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class AgendaTextTest {

    @Test
    fun `plain link keeps the target and drops the brackets`() {
        assertEquals("1:1 with Sam", stripWikiLinks("1:1 with [[Sam]]"))
    }

    @Test
    fun `piped link keeps the alias`() {
        assertEquals(
            "Review with Sam",
            stripWikiLinks("Review with [[People/Sam Smith|Sam]]"),
        )
    }

    @Test
    fun `several links in one title are all unwrapped`() {
        assertEquals(
            "Sam and Alex sync",
            stripWikiLinks("[[Sam]] and [[People/Alex|Alex]] sync"),
        )
    }

    @Test
    fun `text without links is unchanged`() {
        assertEquals("Standup", stripWikiLinks("Standup"))
    }

    @Test
    fun `an unclosed bracket is left alone`() {
        assertEquals("[[Sam", stripWikiLinks("[[Sam"))
    }
}
