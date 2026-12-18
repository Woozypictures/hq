package uk.woozy.hq

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotesMergeTest {
    private fun n(id: String = "a", t: String = "T", b: String = "B", tt: Long = 10, tb: Long = 10, del: Boolean = false, td: Long = 0) = Note(id, t, b, tt, tb, del, td)

    @Test fun editsToDifferentFieldsBothSurvive() {
        val phone = n(t = "Book", tt = 100)            // title changed on the phone
        val desk = n(b = "Chapter 5 notes", tb = 200)  // body changed on the desktop
        val m = NotesMerge.merge(listOf(phone), listOf(desk), 50).single()
        assertEquals("Book", m.title); assertEquals("Chapter 5 notes", m.body)
    }

    @Test fun newestBodyWinsAndTheOtherIsKept() {
        val phone = n(b = "phone", tb = 100)
        val desk = n(b = "desk", tb = 200)
        val m = NotesMerge.merge(listOf(phone), listOf(desk), 50).single()
        assertEquals("desk", m.body); assertEquals(listOf("phone"), m.older)
    }

    @Test fun anOldChangeAlreadySyncedIsNotKeptAsAnOlderCopy() {
        val phone = n(b = "phone", tb = 100)
        val desk = n(b = "desk", tb = 200)
        val m = NotesMerge.merge(listOf(phone), listOf(desk), 150).single()  // phone's edit was before the last sync
        assertEquals("desk", m.body); assertTrue(m.older.isEmpty())
    }

    @Test fun notesOnOneSideOnlyAreKept() {
        val m = NotesMerge.merge(listOf(n("a")), listOf(n("b")), 0)
        assertEquals(setOf("a", "b"), m.map { it.id }.toSet())
    }

    @Test fun deleteWinsUnlessEditedAfterwards() {
        val gone = n(del = true, td = 300)
        assertTrue(NotesMerge.merge(listOf(gone), listOf(n(tb = 200)), 0).single().deleted)
        assertFalse(NotesMerge.merge(listOf(gone), listOf(n(tb = 400)), 0).single().deleted)
    }

    @Test fun mergingTwiceGivesTheSameResult() {
        val a = listOf(n(b = "x", tb = 100), n("b", t = "p", tt = 5))
        val b = listOf(n(b = "y", tb = 200), n("c"))
        val once = NotesMerge.merge(a, b, 0)
        assertEquals(once.toSet(), NotesMerge.merge(b, once, 0).toSet())
        assertEquals(once.toSet(), NotesMerge.merge(once, a, 0).toSet())
    }
}
