package com.meoify.music

import com.meoify.music.playback.SleepTimerController
import com.meoify.music.playback.SleepTimerOption
import com.meoify.music.playback.SleepTimerPlaybackPolicy
import com.meoify.music.playback.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerTest {

    @Test
    fun defaultStateIsOff() {
        val state = SleepTimerState()

        assertEquals(SleepTimerOption.Off, state.option)
        assertNull(state.endsAtMs)
        assertEquals(0L, state.token)
        assertFalse(state.isActive)
        assertFalse(state.isBoundary)
        assertFalse(state.blocksAutoplay)
        assertNull(state.remainingMinutes(0L))
        assertEquals(2, state.effectiveRepeatMode(2))
        assertFalse(SleepTimerPlaybackPolicy().canFinishQueue)
    }

    @Test
    fun defaultControllerIsOffAndCannotBeCleared() = runTest {
        val fixture = TimerFixture(this)

        assertEquals(SleepTimerState(), fixture.controller.state)
        assertFalse(fixture.controller.isCurrent(0L))
        assertFalse(fixture.controller.clear())
        assertTrue(fixture.changes.isEmpty())
        assertTrue(fixture.expirations.isEmpty())
    }

    @Test
    fun countdownRoundsRemainingMinutesUpAndClampsAtZero() {
        val state = SleepTimerState(SleepTimerOption.AfterMinutes(2), endsAtMs = 120_000L)

        assertTrue(state.isActive)
        assertFalse(state.isBoundary)
        assertEquals(2, state.remainingMinutes(0L))
        assertEquals(2, state.remainingMinutes(59_999L))
        assertEquals(1, state.remainingMinutes(60_000L))
        assertEquals(1, state.remainingMinutes(119_999L))
        assertEquals(0, state.remainingMinutes(120_000L))
        assertEquals(0, state.remainingMinutes(180_000L))
    }

    @Test
    fun statesWithoutDeadlineHaveNoRemainingMinutes() {
        for (option in listOf(SleepTimerOption.Off, SleepTimerOption.EndOfTrack, SleepTimerOption.EndOfQueue)) {
            assertNull(SleepTimerState(option).remainingMinutes(42_000L))
        }
    }

    @Test
    fun selectingDurationUsesClockAndExpiresAtExactDeadline() = runTest {
        advanceTimeBy(12_345L)
        val fixture = TimerFixture(this)

        fixture.controller.select(SleepTimerOption.AfterMinutes(2))
        val selected = fixture.controller.state
        assertEquals(SleepTimerOption.AfterMinutes(2), selected.option)
        assertEquals(132_345L, selected.endsAtMs)
        assertEquals(1L, selected.token)
        assertEquals(listOf(selected), fixture.changes)
        assertTrue(fixture.controller.isCurrent(selected.token))
        runCurrent()

        advanceTimeBy(119_999L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)

        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    @Test
    fun selectingDurationReplacesTokenAndCancelsPreviousExpiry() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val oldToken = fixture.controller.state.token
        runCurrent()
        advanceTimeBy(30_000L)

        fixture.controller.select(SleepTimerOption.AfterMinutes(2))
        val selected = fixture.controller.state
        assertEquals(oldToken + 1L, selected.token)
        assertEquals(150_000L, selected.endsAtMs)
        assertFalse(fixture.controller.isCurrent(oldToken))
        assertTrue(fixture.controller.isCurrent(selected.token))
        assertEquals(selected, fixture.changes.last())
        runCurrent()

        advanceTimeBy(30_000L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())

        advanceTimeBy(89_999L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    @Test
    fun selectingSameDurationRestartsCountdownWithNewToken() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val oldToken = fixture.controller.state.token
        runCurrent()
        advanceTimeBy(30_000L)

        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val selected = fixture.controller.state
        assertEquals(oldToken + 1L, selected.token)
        assertEquals(90_000L, selected.endsAtMs)
        runCurrent()

        advanceTimeBy(30_000L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    @Test
    fun nonpositiveDurationSelectsOffAndCancelsCountdown() = runTest {
        for (minutes in listOf(0, -1, Int.MIN_VALUE)) {
            val fixture = TimerFixture(this)
            fixture.controller.select(SleepTimerOption.AfterMinutes(1))
            val oldToken = fixture.controller.state.token
            runCurrent()

            fixture.controller.select(SleepTimerOption.AfterMinutes(minutes))

            assertEquals(SleepTimerState(token = oldToken + 1L), fixture.controller.state)
            assertEquals(fixture.controller.state, fixture.changes.last())
            assertFalse(fixture.controller.isCurrent(oldToken))
            advanceTimeBy(60_000L)
            runCurrent()
            assertTrue(fixture.expirations.isEmpty())
        }
    }

    @Test
    fun boundarySelectionReplacesCountdownAndCancelsExpiry() = runTest {
        for (option in listOf(SleepTimerOption.EndOfTrack, SleepTimerOption.EndOfQueue)) {
            val fixture = TimerFixture(this)
            fixture.controller.select(SleepTimerOption.AfterMinutes(1))
            val oldToken = fixture.controller.state.token
            runCurrent()

            fixture.controller.select(option)
            val selected = fixture.controller.state

            assertEquals(option, selected.option)
            assertNull(selected.endsAtMs)
            assertEquals(oldToken + 1L, selected.token)
            assertTrue(selected.isActive)
            assertTrue(selected.isBoundary)
            assertFalse(fixture.controller.isCurrent(oldToken))
            assertTrue(fixture.controller.isCurrent(selected.token))
            advanceTimeBy(120_000L)
            runCurrent()
            assertEquals(selected, fixture.controller.state)
            assertTrue(fixture.expirations.isEmpty())
        }
    }

    @Test
    fun selectingOffCancelsCountdownWithoutCompletion() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val oldToken = fixture.controller.state.token
        runCurrent()
        advanceTimeBy(30_000L)

        fixture.controller.select(SleepTimerOption.Off)

        assertEquals(SleepTimerState(token = oldToken + 1L), fixture.controller.state)
        assertEquals(fixture.controller.state, fixture.changes.last())
        assertFalse(fixture.controller.isCurrent(oldToken))
        advanceTimeBy(120_000L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())
    }

    @Test
    fun staleTokenCannotClearNewerSelection() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val staleToken = fixture.controller.state.token
        fixture.controller.select(SleepTimerOption.AfterMinutes(2))
        val selected = fixture.controller.state
        val changeCount = fixture.changes.size

        assertFalse(fixture.controller.clear(staleToken))
        assertEquals(selected, fixture.controller.state)
        assertEquals(changeCount, fixture.changes.size)
        assertTrue(fixture.controller.isCurrent(selected.token))
        runCurrent()
        advanceTimeBy(120_000L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    @Test
    fun clearingCurrentTokenTurnsOffWithoutCompletion() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val token = fixture.controller.state.token
        runCurrent()

        assertTrue(fixture.controller.clear(token))
        assertEquals(SleepTimerState(token = token + 1L), fixture.controller.state)
        assertFalse(fixture.controller.isCurrent(token))
        assertFalse(fixture.controller.clear(token))
        assertFalse(fixture.controller.clear())
        assertEquals(2, fixture.changes.size)
        advanceTimeBy(120_000L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())
    }

    @Test
    fun trackOrQueueReplacementCancelsBoundaryTimers() = runTest {
        // Both playback replacement paths use the controller's onTrackReplaced hook.
        for (option in listOf(SleepTimerOption.EndOfTrack, SleepTimerOption.EndOfQueue)) {
            val fixture = TimerFixture(this)
            fixture.controller.select(option)
            val token = fixture.controller.state.token

            fixture.controller.onTrackReplaced()

            assertEquals(SleepTimerState(token = token + 1L), fixture.controller.state)
            assertFalse(fixture.controller.isCurrent(token))
            assertEquals(fixture.controller.state, fixture.changes.last())
            fixture.controller.onTrackReplaced()
            assertEquals(2, fixture.changes.size)
            runCurrent()
            assertTrue(fixture.expirations.isEmpty())
        }
    }

    @Test
    fun trackOrQueueReplacementPreservesCountdown() = runTest {
        val fixture = TimerFixture(this)
        fixture.controller.select(SleepTimerOption.AfterMinutes(1))
        val selected = fixture.controller.state
        runCurrent()
        advanceTimeBy(30_000L)

        fixture.controller.onTrackReplaced()

        assertEquals(selected, fixture.controller.state)
        assertEquals(1, fixture.changes.size)
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    @Test
    fun skippingTrackCancelsOnlyEndOfTrack() = runTest {
        for (option in listOf(
            SleepTimerOption.Off,
            SleepTimerOption.EndOfTrack,
            SleepTimerOption.EndOfQueue,
            SleepTimerOption.AfterMinutes(1),
        )) {
            val fixture = TimerFixture(this)
            fixture.controller.select(option)
            val selected = fixture.controller.state
            runCurrent()

            fixture.controller.onTrackSkipped()

            if (option == SleepTimerOption.EndOfTrack) {
                assertEquals(SleepTimerState(token = selected.token + 1L), fixture.controller.state)
                assertEquals(2, fixture.changes.size)
            } else {
                assertEquals(selected, fixture.controller.state)
                assertEquals(1, fixture.changes.size)
            }
            advanceTimeBy(60_000L)
            runCurrent()
            if (option is SleepTimerOption.AfterMinutes) {
                assertEquals(listOf(selected.token), fixture.expirations)
            } else {
                assertTrue(fixture.expirations.isEmpty())
            }
        }
    }

    @Test
    fun boundaryTimersDisableEffectiveRepeatAndClearingRestoresPreference() = runTest {
        for (preferred in 0..2) {
            for (option in listOf(
                SleepTimerOption.Off,
                SleepTimerOption.AfterMinutes(1),
                SleepTimerOption.EndOfTrack,
                SleepTimerOption.EndOfQueue,
            )) {
                val fixture = TimerFixture(this)
                fixture.controller.select(option)
                val policy = SleepTimerPlaybackPolicy(fixture.controller.state, preferredRepeatMode = preferred)
                val expected = if (option == SleepTimerOption.EndOfTrack || option == SleepTimerOption.EndOfQueue) {
                    0
                } else {
                    preferred
                }

                assertEquals(expected, fixture.controller.state.effectiveRepeatMode(preferred))
                assertEquals(expected, policy.effectiveRepeatMode)
                assertEquals(preferred, policy.preferredRepeatMode)

                fixture.controller.clear()
                val clearedPolicy = policy.copy(timer = fixture.controller.state)
                assertEquals(preferred, clearedPolicy.effectiveRepeatMode)
                assertEquals(preferred, clearedPolicy.preferredRepeatMode)
            }
        }
    }

    @Test
    fun onlyEndOfQueueBlocksAutoplay() {
        assertFalse(SleepTimerState().blocksAutoplay)
        assertFalse(SleepTimerState(SleepTimerOption.AfterMinutes(5)).blocksAutoplay)
        assertFalse(SleepTimerState(SleepTimerOption.EndOfTrack).blocksAutoplay)
        assertTrue(SleepTimerState(SleepTimerOption.EndOfQueue).blocksAutoplay)
    }

    @Test
    fun queueCanFinishOnlyWithEndOfQueueAndNoPendingLoads() {
        for (option in listOf(
            SleepTimerOption.Off,
            SleepTimerOption.AfterMinutes(5),
            SleepTimerOption.EndOfTrack,
            SleepTimerOption.EndOfQueue,
        )) {
            val policy = SleepTimerPlaybackPolicy(SleepTimerState(option), pendingQueueLoads = 0)
            assertEquals(option == SleepTimerOption.EndOfQueue, policy.canFinishQueue)
            for (pending in listOf(1, 2, Int.MAX_VALUE)) {
                assertFalse(policy.copy(pendingQueueLoads = pending).canFinishQueue)
            }
        }
    }

    @Test
    fun pendingNewTargetCannotArmPreviouslyLoadedTrack() {
        for (pending in listOf(0, 1, 2)) {
            val policy = SleepTimerPlaybackPolicy(
                timer = SleepTimerState(SleepTimerOption.EndOfTrack),
                pendingQueueLoads = pending,
                targetItemToken = "target-B",
            )

            assertFalse(policy.canArmEndOfTrack("loaded-A"))
        }
    }

    @Test
    fun missingTargetOrCurrentItemTokenCannotArmEndOfTrack() {
        val missingTarget = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfTrack),
        )

        assertNull(missingTarget.targetItemToken)
        assertFalse(missingTarget.canArmEndOfTrack(null))
        assertFalse(missingTarget.canArmEndOfTrack("loaded-A"))
        assertFalse(missingTarget.copy(targetItemToken = "target-B").canArmEndOfTrack(null))
    }

    @Test
    fun loadedTargetArmsEndOfTrackDespitePendingUpcomingPrefetch() {
        for (pending in listOf(0, 1, 2, Int.MAX_VALUE)) {
            val policy = SleepTimerPlaybackPolicy(
                timer = SleepTimerState(SleepTimerOption.EndOfTrack),
                pendingQueueLoads = pending,
                targetItemToken = "loaded-B",
            )

            assertTrue(policy.canArmEndOfTrack("loaded-B"))
        }
    }

    @Test
    fun sameSongWithDifferentOccurrenceTokenCannotArmEndOfTrack() {
        // The song content is identical; only its queue occurrence differs.
        val firstOccurrence = "song-123:occurrence-1"
        val secondOccurrence = "song-123:occurrence-2"
        val policy = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfTrack),
            targetItemToken = secondOccurrence,
        )

        assertFalse(policy.canArmEndOfTrack(firstOccurrence))
        assertTrue(policy.canArmEndOfTrack(secondOccurrence))
    }

    @Test
    fun nonTrackTimerModesNeverArmEndOfTrackEvenWithMatchingToken() {
        for (option in listOf(
            SleepTimerOption.Off,
            SleepTimerOption.AfterMinutes(5),
            SleepTimerOption.EndOfQueue,
        )) {
            val policy = SleepTimerPlaybackPolicy(
                timer = SleepTimerState(option),
                targetItemToken = "loaded-A",
            )

            assertFalse(policy.canArmEndOfTrack("loaded-A"))
            assertFalse(policy.canArmEndOfTrack("loaded-B"))
            assertFalse(policy.canArmEndOfTrack(null))
        }
    }

    @Test
    fun queueCompletionRequiresANonemptyCommittedSnapshot() {
        val policy = SleepTimerPlaybackPolicy(timer = SleepTimerState(SleepTimerOption.EndOfQueue))

        assertFalse(policy.hasSettledQueue(emptyList()))
        assertFalse(policy.hasSettledQueue(listOf("item-A")))
        assertFalse(policy.copy(expectedQueueItemTokens = listOf("item-A")).hasSettledQueue(emptyList()))
        assertTrue(policy.copy(expectedQueueItemTokens = listOf("item-A")).hasSettledQueue(listOf("item-A")))
    }

    @Test
    fun queueCompletionWaitsForAdditionsAndRemovalsEvenWhenTailIsUnchanged() {
        val policy = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfQueue),
            expectedQueueItemTokens = listOf("item-A", "inserted-B", "tail-C"),
        )

        assertFalse(policy.hasSettledQueue(listOf("item-A", "tail-C")))
        assertTrue(policy.hasSettledQueue(listOf("item-A", "inserted-B", "tail-C")))
        val removed = policy.copy(expectedQueueItemTokens = listOf("item-A", "tail-C"))
        assertFalse(removed.hasSettledQueue(listOf("item-A", "inserted-B", "tail-C")))
        assertTrue(removed.hasSettledQueue(listOf("item-A", "tail-C")))
    }

    @Test
    fun queueCompletionDistinguishesReorderedDuplicateSongOccurrences() {
        val first = "same-song:occurrence-1"
        val second = "same-song:occurrence-2"
        val policy = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfQueue),
            expectedQueueItemTokens = listOf(first, second, "tail"),
        )

        assertFalse(policy.hasSettledQueue(listOf(second, first, "tail")))
        assertFalse(policy.hasSettledQueue(listOf(first, first, "tail")))
        assertTrue(policy.hasSettledQueue(listOf(first, second, "tail")))
    }

    @Test
    fun matchingQueueSnapshotCannotFinishWhileResolutionIsPending() {
        val policy = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfQueue),
            expectedQueueItemTokens = listOf("item-A"),
        )

        for (pending in listOf(1, 2, Int.MAX_VALUE)) {
            assertFalse(policy.copy(pendingQueueLoads = pending).hasSettledQueue(listOf("item-A")))
        }
        assertTrue(policy.hasSettledQueue(listOf("item-A")))
    }

    @Test
    fun otherTimerModesNeverSettleAQueueForCompletion() {
        for (option in listOf(
            SleepTimerOption.Off,
            SleepTimerOption.AfterMinutes(5),
            SleepTimerOption.EndOfTrack,
        )) {
            val policy = SleepTimerPlaybackPolicy(
                timer = SleepTimerState(option),
                expectedQueueItemTokens = listOf("item-A"),
            )
            assertFalse(policy.hasSettledQueue(listOf("item-A")))
        }
    }

    @Test
    fun missingOccurrenceTokensCannotAcknowledgeQueueCommands() {
        val policy = SleepTimerPlaybackPolicy(
            timer = SleepTimerState(SleepTimerOption.EndOfQueue),
            expectedQueueItemTokens = listOf("item-A", "item-B"),
        )

        assertFalse(policy.hasSettledQueue(listOf("item-A", null)))
        assertFalse(policy.hasSettledQueue(listOf(null, "item-B")))
        assertFalse(policy.hasSettledQueue(listOf("item-A", null, "item-B")))
    }

    @Test
    fun largeMinuteDurationUsesLongArithmetic() = runTest {
        advanceTimeBy(12_345L)
        val fixture = TimerFixture(this)
        val durationMs = Int.MAX_VALUE.toLong() * 60_000L

        fixture.controller.select(SleepTimerOption.AfterMinutes(Int.MAX_VALUE))
        val selected = fixture.controller.state
        assertEquals(12_345L + durationMs, selected.endsAtMs)
        assertEquals(Int.MAX_VALUE, selected.remainingMinutes(testScheduler.currentTime))
        runCurrent()

        advanceTimeBy(durationMs - 1L)
        runCurrent()
        assertTrue(fixture.expirations.isEmpty())
        assertEquals(1, selected.remainingMinutes(testScheduler.currentTime))
        advanceTimeBy(1L)
        runCurrent()
        assertEquals(0, selected.remainingMinutes(testScheduler.currentTime))
        assertEquals(listOf(selected.token), fixture.expirations)
    }

    private class TimerFixture(testScope: TestScope) {
        val changes = mutableListOf<SleepTimerState>()
        val expirations = mutableListOf<Long>()
        val controller = SleepTimerController(
            scope = CoroutineScope(
                testScope.backgroundScope.coroutineContext + StandardTestDispatcher(testScope.testScheduler),
            ),
            nowMs = { testScope.testScheduler.currentTime },
            onChanged = { changes += it },
            onExpired = { expirations += it },
        )
    }
}
