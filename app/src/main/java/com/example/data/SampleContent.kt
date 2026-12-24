package com.example.data

/**
 * Exactly one clearly labelled "Sample" chapter for Mathematics so students can try every study
 * flow immediately (including offline) while teachers prepare textbook content.
 * No YouTube links are invented. All other 12 subjects intentionally remain empty ("Content coming soon").
 */
object SampleContent {
    const val SAMPLE_SUBJECT_ID = "mathematics"
    const val SAMPLE_CHAPTER = "Sample Chapter: Linear Equations"

    val items: List<ContentItem> = listOf(
        ContentItem(
            id = "sample_math_obj_1",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_OBJECTIVE,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 6L,
            title = "Isolate the variable",
            body = "Use inverse operations on both sides of an equation to solve for an unknown variable.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_obj_2",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_OBJECTIVE,
            topic = "Checking solutions",
            pageStart = 4L,
            pageEnd = 8L,
            title = "Verify answers by substitution",
            body = "Substitute your solution back into the original equation to verify both sides are equal.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_note_1",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_NOTE,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 3L,
            title = "Sample Note: Balance Method",
            body = "A linear equation has the form ax + b = c where a is not zero.\n\n1. Undo addition or subtraction first.\n2. Undo multiplication or division next.\n3. Always do the same operation to both sides so the equation stays balanced.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_note_2",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_NOTE,
            topic = "Checking solutions",
            pageStart = 4L,
            pageEnd = 6L,
            title = "Sample Note: Check Every Solution",
            body = "Replace the variable with your answer in the original equation. If the left-hand side equals the right-hand side, your solution is correct.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_exp_light",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_EXPLANATION,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 5L,
            level = "light",
            title = "Linear Equations (Light)",
            body = "Think of an equation like a balanced scale. Whatever you add, subtract, multiply, or divide on one side, do the exact same thing on the other side.\n\nQuick example:\n2x + 3 = 11\nSubtract 3 from both sides -> 2x = 8\nDivide both sides by 2 -> x = 4.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_exp_medium",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_EXPLANATION,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 5L,
            level = "medium",
            title = "Linear Equations (Medium)",
            body = "A one-variable linear equation puts the variable to the first power only (for example, ax + b = c with a != 0).\n\nSteps to solve:\n1. Simplify each side (combine like terms, clear parentheses).\n2. Move variable terms to one side and constant numbers to the other side.\n3. Divide by the coefficient of the variable.\n4. Check your answer by substituting back.\n\nExample:\n3(x - 2) = 12\n3x - 6 = 12\n3x = 18\nx = 6.\nCheck: 3(6 - 2) = 3(4) = 12.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_exp_detailed",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_EXPLANATION,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 6L,
            level = "detailed",
            title = "Linear Equations (Detailed)",
            body = "Linear equations in one variable represent a straight-line balance relationship where the highest exponent on x is 1.\n\nGeneral Form: ax + b = c (a != 0)\nExact solution: x = (c - b) / a\n\nWhen variables appear on both sides (ax + b = cx + d):\n- Subtract cx from both sides: (a - c)x + b = d\n- Subtract b from both sides: (a - c)x = d - b\n- If a != c, there is one solution: x = (d - b) / (a - c).\n- If a = c and b = d, every real number is a solution (identity).\n- If a = c and b != d, there is no solution (contradiction).\n\nWorked Example:\n5x - 4 = 2x + 11\n3x - 4 = 11 -> 3x = 15 -> x = 5.\nCheck LHS: 5(5) - 4 = 21. Check RHS: 2(5) + 11 = 21.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_q_1",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_QUESTION,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 3L,
            difficulty = "easy",
            title = "Solve for x: 2x + 4 = 10",
            body = "Subtract 4 from both sides to get 2x = 6, then divide by 2 to find x = 3.",
            options = listOf("x = 2", "x = 3", "x = 4", "x = 7"),
            answerIndex = 1L,
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_q_2",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_QUESTION,
            topic = "Solving one-variable linear equations",
            pageStart = 2L,
            pageEnd = 4L,
            difficulty = "easy",
            title = "Solve for y: y - 7 = 12",
            body = "Add 7 to both sides: y = 12 + 7 = 19.",
            options = listOf("y = 5", "y = 17", "y = 19", "y = 21"),
            answerIndex = 2L,
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_q_3",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_QUESTION,
            topic = "Solving one-variable linear equations",
            pageStart = 3L,
            pageEnd = 5L,
            difficulty = "medium",
            title = "Solve for x: 3(x - 2) = 15",
            body = "Divide both sides by 3 to get x - 2 = 5, then add 2 to get x = 7.",
            options = listOf("x = 3", "x = 5", "x = 7", "x = 9"),
            answerIndex = 2L,
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_q_4",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_QUESTION,
            topic = "Checking solutions",
            pageStart = 4L,
            pageEnd = 6L,
            difficulty = "medium",
            title = "Which value solves 5x - 4 = 2x + 11?",
            body = "Subtract 2x to get 3x - 4 = 11, add 4 to get 3x = 15, so x = 5.",
            options = listOf("x = 3", "x = 4", "x = 5", "x = 6"),
            answerIndex = 2L,
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_q_5",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_QUESTION,
            topic = "Checking solutions",
            pageStart = 5L,
            pageEnd = 6L,
            difficulty = "hard",
            title = "What happens when solving 4x + 2 = 4x + 9?",
            body = "Subtracting 4x from both sides leaves 2 = 9, which is false. The equation has no solution.",
            options = listOf("x = 0", "x = 7", "All real numbers", "No solution"),
            answerIndex = 3L,
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_fc_1",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_FLASHCARD,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 3L,
            title = "What is the general form of a linear equation in one variable?",
            body = "ax + b = c, where a is not equal to 0.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_fc_2",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_FLASHCARD,
            topic = "Checking solutions",
            pageStart = 4L,
            pageEnd = 6L,
            title = "How do you check if your solution to an equation is correct?",
            body = "Substitute your value back into the original equation and check that both sides are equal.",
            reviewed = true,
            isSample = true
        ),
        ContentItem(
            id = "sample_math_tip_1",
            subject = "Mathematics",
            chapter = SAMPLE_CHAPTER,
            type = ContentItem.TYPE_TIP,
            topic = "Solving one-variable linear equations",
            pageStart = 1L,
            pageEnd = 6L,
            title = "Write one step per line",
            body = "Keep equal signs lined up vertically. It cuts down sign mistakes and makes checking your work twice as fast.",
            reviewed = true,
            isSample = true
        )
    )

    fun forSubject(subjectId: String): List<ContentItem> {
        return if (subjectId == SAMPLE_SUBJECT_ID) items else emptyList()
    }
}
