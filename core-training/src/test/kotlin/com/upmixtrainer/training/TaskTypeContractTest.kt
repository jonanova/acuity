package com.upmixtrainer.training

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the contract between a task type and the question that carries it.
 *
 * This exists because of a real crash: mix balance declared itself a MATCH
 * task but inherited a question builder that only ever filled in the fields a
 * multiple-choice question needs. Committing an answer then threw "Not a match
 * question" and the session died. Nothing in the type system connects the two,
 * so it is checked here instead.
 */
class TaskTypeContractTest {

    private val exercises = CategoryRegistry.availableExercises

    @Test
    fun `match categories produce questions that can actually be answered`() {
        var checked = 0
        for (exercise in exercises) {
            for (level in exercise.levels) {
                if (exercise.taskTypeFor(level) != TaskType.MATCH) continue
                checked += 1

                val question = exercise.nextQuestion(
                    index = 0,
                    level = level,
                    taskType = TaskType.MATCH,
                    compensateLevel = true,
                    random = Random(level.level),
                )

                assertEquals(
                    "${exercise.id} level ${level.level} asked for MATCH but built " +
                        "a ${question.taskType} question",
                    TaskType.MATCH,
                    question.taskType,
                )
                assertNotNull(
                    "${exercise.id} level ${level.level} has no match target, so " +
                        "committing an answer would throw",
                    question.matchTarget,
                )
                assertNotNull(
                    "${exercise.id} level ${level.level} has no match range, so the " +
                        "control has nothing to sweep over",
                    question.matchRange,
                )
                assertTrue(
                    "${exercise.id} level ${level.level} has a tolerance of " +
                        "${question.matchTolerance}, which nothing could satisfy",
                    (question.matchTolerance ?: 0.0) > 0.0,
                )

                val target = question.matchTarget!!
                val range = question.matchRange!!
                assertTrue(
                    "${exercise.id} level ${level.level}: target $target is outside " +
                        "the range the listener can set ($range)",
                    target in range,
                )
            }
        }

        // A test that silently checks nothing is worse than no test, and this
        // one would go quiet the moment a registry filter changed.
        assertTrue("no match categories were checked", checked > 0)
    }

    @Test
    fun `no category advertises a task type it never produces`() {
        // Four exercises declared IDENTIFY plus a second type but never
        // overrode taskTypeFor, so the default returned taskTypes.first() and
        // the second mode never ran. Nothing failed: the threshold rungs just
        // quietly stayed multiple choice, which is the hardest possible way to
        // ask a question that is already at the limit of hearing.
        for (exercise in exercises) {
            val produced = exercise.levels.map { exercise.taskTypeFor(it) }.toSet()
            val declared = exercise.taskTypes

            assertTrue(
                "${exercise.id} produces $produced, which is not among the " +
                    "declared $declared",
                declared.containsAll(produced),
            )
            assertEquals(
                "${exercise.id} declares $declared but only ever produces $produced",
                declared,
                produced,
            )
        }
    }

    @Test
    fun `the correct value can be read from any question without throwing`() {
        // Auditioning the correct answer used to read options[correctIndex],
        // which throws on a match question because those carry their answer in
        // matchTarget and can legitimately have no options at all. Clicking
        // "hear the correct answer" after a ring-out therefore crashed.
        for (exercise in exercises) {
            for (level in exercise.levels) {
                val question = exercise.nextQuestion(
                    index = 0,
                    level = level,
                    taskType = exercise.taskTypeFor(level),
                    compensateLevel = true,
                    random = Random(level.level),
                )

                val value = question.correctValue
                assertNotNull(
                    "${exercise.id} level ${level.level} cannot report its correct value",
                    value,
                )
            }
        }
    }

    @Test
    fun `selection categories produce enough options to choose between`() {
        for (exercise in exercises) {
            for (level in exercise.levels) {
                if (exercise.taskTypeFor(level) == TaskType.MATCH) continue

                val question = exercise.nextQuestion(
                    index = 0,
                    level = level,
                    taskType = exercise.taskTypeFor(level),
                    compensateLevel = true,
                    random = Random(level.level),
                )

                assertTrue(
                    "${exercise.id} level ${level.level} offers ${question.options.size} options",
                    question.options.size >= 2,
                )
                assertTrue(
                    "${exercise.id} level ${level.level} has correct index " +
                        "${question.correctIndex} with ${question.options.size} options",
                    question.correctIndex in question.options.indices,
                )
            }
        }
    }
}




