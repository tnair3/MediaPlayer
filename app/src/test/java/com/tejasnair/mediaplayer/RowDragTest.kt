package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.SideDraft
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.ui.screens.ListDrag
import com.tejasnair.mediaplayer.ui.screens.ListPlaces
import com.tejasnair.mediaplayer.ui.screens.RowDrag
import com.tejasnair.mediaplayer.ui.screens.RowHeights
import com.tejasnair.mediaplayer.ui.screens.RowMover
import com.tejasnair.mediaplayer.ui.screens.RowPlace
import com.tejasnair.mediaplayer.ui.screens.SongDrag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

class RowDragTest {

    /** Lays rows out like a LazyColumn: once a frame, and following its top row unless told to hold still. */
    private class FakeList(
        private val height: Int,
        override val top: Float = 0f,
        private val rows: () -> List<Pair<String, Int>>
    ) : ListPlaces {
        override val bottom = height.toFloat()
        private var shown = rows()
        private var firstIndex = 0
        private var firstOffset = 0
        private var isHeld = false
        var visible = emptyMap<Any, RowPlace>()
            private set

        init { layOut() }

        override fun find(key: Any) = visible[key]
        override fun holdStill() { isHeld = true }

        override fun scroll(distance: Float) {
            firstOffset += distance.roundToInt()
            place()
        }

        fun layOut() {
            val firstKey = shown.getOrNull(firstIndex)?.first
            shown = rows()
            if (!isHeld) firstIndex = shown.indexOfFirst { it.first == firstKey }.coerceAtLeast(0)
            isHeld = false
            place()
        }

        private fun place() {
            val before = shown.take(firstIndex).sumOf { it.second }
            val total = shown.sumOf { it.second }
            val scrolled = (before + firstOffset).coerceIn(0, (total - height).coerceAtLeast(0))
            var y = -scrolled
            visible = buildMap {
                shown.forEachIndexed { index, (key, size) ->
                    if (y <= 0 && y + size > 0) {
                        firstIndex = index
                        firstOffset = -y
                    }
                    if (y + size > 0 && y < height) put(key, RowPlace(y, size))
                    y += size
                }
            }
        }
    }

    // Drags one row about, checking on every frame that it is under the finger and nothing else jumps
    private fun dragAbout(list: FakeList, key: String, mover: RowMover, order: () -> List<String>, seed: Int) {
        val random = Random(seed)
        val drag = RowDrag(list)
        drag.start(key)
        var finger = list.find(key)!!.top.toFloat()
        var target = finger.toInt()
        repeat(2000) { frame ->
            // Long enough in one place to scroll at the edges
            if (frame % 40 == 0) target = random.nextInt(-100, 1100)
            repeat(random.nextInt(1, 4)) {
                val step = (target - finger) / 5
                finger += step
                drag.move(step)
            }
            val orderBefore = order()
            drag.onFrame(scrollStep = 12f, edge = 72f, mover = mover)
            val scrolled = list.visible
            list.layOut()

            val place = list.find(key)
            assertTrue("The row went off the screen", place != null)
            assertEquals(finger, place!!.top + drag.offsetOf(key), 0.01f)

            // Rows outside of the ones that changed places stay exactly where they were
            val orderAfter = order()
            val changed = orderBefore.indices.filter { orderBefore[it] != orderAfter[it] }
            val moved = if (changed.isEmpty()) emptySet() else orderAfter.subList(changed.first(), changed.last() + 1).toSet()
            scrolled.forEach { (row, was) ->
                val now = list.find(row)
                if (row !in moved && now != null) assertTrue("$row jumped", was.top == now.top)
            }
        }
    }

    @Test
    fun aRowStaysUnderTheFinger_inAListOfSongs() {
        val songs = List(40) { "song$it" }
        repeat(20) { seed ->
            val order = ListDrag<String> { it }.apply { start(songs, "song3") }
            val list = FakeList(1000) { listOf("heading" to 120) + order.draft!!.map { it to 58 } }
            dragAbout(list, "song3", order, { listOf("heading") + order.draft!! }, seed)
        }
    }

    @Test
    fun aRowStaysUnderTheFinger_betweenTheSidesOfAVinyl() {
        repeat(20) { seed ->
            var draft = VinylDraft(
                vinylId = "vinyl",
                title = "",
                sides = List(6) { side ->
                    SideDraft("$side", "Side $side", if (side == 2) emptyList() else List(5) { "$side-$it" })
                }
            )
            fun rows() = listOf("header" to 400) + draft.sides.flatMap { side ->
                listOf("top${side.sideId}" to 68) + side.songIds.map { it to 58 } + ("bottom${side.sideId}" to 76)
            }
            val mover = SongDrag({ draft }, { draft = it }).apply {
                songId = "0-3"
                heights = RowHeights(song = 58, sideTop = 68, sideBottom = 76)
            }
            dragAbout(FakeList(1000, top = 100f, rows = ::rows), "0-3", mover, { rows().map { it.first } }, seed)
        }
    }

    @Test
    fun aRowHeldAtTheBottom_scrollsToTheEndOfTheList() {
        val songs = List(40) { "song$it" }
        val order = ListDrag<String> { it }.apply { start(songs, "song0") }
        val list = FakeList(1000) { order.draft!!.map { it to 58 } }
        val drag = RowDrag(list)
        list.scroll(0f)
        drag.start("song0")
        drag.move(980f)
        repeat(300) {
            drag.onFrame(scrollStep = 12f, edge = 72f, mover = order)
            list.layOut()
        }
        assertEquals("song0", order.draft!!.last())
        assertTrue(abs(list.find("song0")!!.top - (1000 - 58)) <= 1)
    }

    @Test
    fun lettingGo_startsFromWhereTheRowIsDrawn() {
        val order = ListDrag<String> { it }.apply { start(listOf("a", "b", "c"), "b") }
        val drag = RowDrag(FakeList(1000) { order.draft!!.map { it to 100 } })
        drag.start("b")
        drag.move(30f)
        drag.end()
        assertEquals(30f, drag.offsetOf("b"))
        assertTrue(drag.isRaised("b"))

        // Catching it on the way back doesn't make it jump
        drag.start("b")
        assertEquals(30f, drag.offsetOf("b"))
    }
}
