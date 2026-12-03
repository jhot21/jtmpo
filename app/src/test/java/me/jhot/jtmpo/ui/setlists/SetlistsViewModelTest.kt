package me.jhot.jtmpo.ui.setlists

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import me.jhot.jtmpo.audio.ClickOutput
import me.jhot.jtmpo.data.JtmpoDatabase
import me.jhot.jtmpo.data.Repository
import me.jhot.jtmpo.domain.ClickPattern
import me.jhot.jtmpo.domain.Rhythm
import me.jhot.jtmpo.domain.TimeSignature
import me.jhot.jtmpo.playback.PlaybackBinding
import me.jhot.jtmpo.playback.PlaybackController
import me.jhot.jtmpo.testutil.TestViewModels
import org.junit.After
import me.jhot.jtmpo.testutil.testSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private class CallLog : ClickOutput {
    val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
    override fun start() { calls += "start" }
    override fun stop() { calls += "stop" }
    override fun setClicksPerMinute(cpm: Double) { calls += "cpm:${cpm.toInt()}" }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SetlistsViewModelTest {
    private lateinit var db: JtmpoDatabase
    private lateinit var repo: Repository
    private lateinit var output: CallLog
    private lateinit var playback: PlaybackController
    private lateinit var scope: CoroutineScope

    private fun r(tempo: Int) = Rhythm(tempo, TimeSignature(4, 4), ClickPattern(4))

    private val vms = TestViewModels()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, JtmpoDatabase::class.java).allowMainThreadQueries().build()
        repo = Repository(db)
        output = CallLog()
        playback = PlaybackController(output)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        PlaybackBinding(repo, playback, scope).start()
    }

    @After
    fun tearDown() {
        vms.shutdown()
        // Wait for the binding to stop so it cannot touch the database or Main after teardown.
        runBlocking { scope.coroutineContext[Job]!!.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun sortChoiceSurvivesANewViewModel() = runBlocking {
        // One store shared by both view models: a second view model must read the choice from it, not from memory.
        val settings = testSettings()
        val first = vms.track(SetlistsViewModel(repo, settings))
        first.setSort(SetlistSort.AZ)
        withTimeout(5_000) { first.ui.first { it.sort == SetlistSort.AZ } }
        val second = vms.track(SetlistsViewModel(repo, settings))
        assertEquals(SetlistSort.AZ, withTimeout(5_000) { second.ui.first { it.sort == SetlistSort.AZ } }.sort)
    }

    private suspend fun awaitOrder(vm: SetlistsViewModel, sort: SetlistSort, reversed: Boolean, vararg names: String) {
        withTimeout(5_000) {
            vm.ui.first {
                it.sort == sort && (sort in it.reversed) == reversed && it.setlists.map { s -> s.name } == names.toList()
            }
        }
    }

    @Test
    fun tappingTheDefaultSortShowsNeverPlayedFirst() = runBlocking {
        val played = repo.createSetlist("Played")
        repo.createSetlist("Never")
        repo.markPlayed(played)
        val vm = vms.track(SetlistsViewModel(repo, testSettings()))
        awaitOrder(vm, SetlistSort.RECENT, false, "Played", "Never")
        vm.setSort(SetlistSort.RECENT)
        awaitOrder(vm, SetlistSort.RECENT, true, "Never", "Played")
    }

    @Test
    fun reversedNameSortSurvivesSwitchingAndANewViewModel() = runBlocking {
        repo.createSetlist("a")
        repo.createSetlist("B")
        val settings = testSettings()
        val vm = vms.track(SetlistsViewModel(repo, settings))
        vm.setSort(SetlistSort.AZ)
        vm.setSort(SetlistSort.AZ)
        awaitOrder(vm, SetlistSort.AZ, true, "B", "a")
        vm.setSort(SetlistSort.RECENT)
        awaitOrder(vm, SetlistSort.RECENT, false, "B", "a")
        vm.setSort(SetlistSort.AZ)
        awaitOrder(vm, SetlistSort.AZ, true, "B", "a")
        awaitOrder(vms.track(SetlistsViewModel(repo, settings)), SetlistSort.AZ, true, "B", "a")
    }

    @Test
    fun deletingTheLoadedSetlistStopsTheClickAndUndoDoesNotRestartIt() = runBlocking {
        val songs = listOf(repo.createSong("Song One", null, r(100), null), repo.createSong("Song Two", null, r(120), null))
        val id = repo.createSetlist("Setlist A")
        repo.addSongs(id, songs)
        val vm = vms.track(SetlistsViewModel(repo, testSettings()))
        playback.load(id, repo.entries(id).first(), 0)
        playback.play()

        vm.delete(id)
        val offer = withTimeout(5_000) { vm.undo.first { it != null } }
        assertEquals("Setlist A", offer?.name)
        withTimeout(5_000) { playback.state.first { !it.isPlaying } }
        assertEquals("stop", output.calls.last())
        output.calls.clear()

        vm.undoDelete()
        vm.undoDelete() // a double tap is harmless
        assertNull(vm.undo.value)
        withTimeout(5_000) { vm.ui.first { it.setlists.singleOrNull()?.name == "Setlist A" } }
        withTimeout(5_000) { playback.state.first { it.entries.size == 2 } }
        assertFalse(playback.state.value.isPlaying)
        assertFalse("start" in output.calls)
        assertEquals(2, repo.entries(id).first().size)
    }

    @Test
    fun dismissedUndoLeavesTheSetlistDeleted() = runBlocking {
        val id = repo.createSetlist("Setlist A")
        val vm = vms.track(SetlistsViewModel(repo, testSettings()))
        vm.delete(id)
        withTimeout(5_000) { vm.undo.first { it != null } }
        vm.dismissUndo()
        vm.undoDelete()
        assertNull(vm.undo.value)
        assertEquals(emptyList<Any>(), repo.setlists().first())
    }

    @Test
    fun shareJsonIsNullForEmptySetlist() = runBlocking {
        val id = repo.createSetlist("Setlist A")
        val vm = vms.track(SetlistsViewModel(repo, testSettings()))
        assertNull(vm.shareJson(id))
        assertNull(vm.shareJson(id + 99))
    }

    @Test
    fun shareJsonDecodesBackToTheSetlist() = runBlocking {
        val songs = listOf(repo.createSong("Song One", null, r(100), null), repo.createSong("Song Two", null, r(120), null))
        val id = repo.createSetlist("Setlist A")
        repo.addSongs(id, songs)
        val vm = vms.track(SetlistsViewModel(repo, testSettings()))
        val (name, json) = vm.shareJson(id)!!
        assertEquals("Setlist A", name)
        val decoded = me.jhot.jtmpo.share.SetlistFileCodec.decode(json).getOrThrow()
        assertEquals("Setlist A", decoded.name)
        assertEquals(listOf("Song One", "Song Two"), decoded.songs.map { it.title })
        assertEquals(2, decoded.entries.size)
    }
}
