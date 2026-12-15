package com.rafiq.app.data

/**
 * What the app should tell the person to do next, computed from what actually exists.
 * No roles, no modes: the same structure serves a school subject, a teacher's material
 * and a researcher's map.
 */
object Starter {

    /** One line that tells the person what to do next, based on what actually exists. */
    fun nextStep(): NextStep {
        val stats = Repo.stats()
        return when {
            stats.subjects == 0 -> NextStep(
                "ابدأ بمادتك",
                "اكتب اسم المادة أو الشغل اللي بتشتغل عليه. تحتها الأبواب، وتحت كل باب الموضوعات.",
                "أضف مادة",
                NextStep.Action.ADD_SUBJECT
            )
            stats.topics == 0 -> NextStep(
                "المادة فاضية",
                "ضيف الأبواب والموضوعات اللي هتذاكرها أو تشرحها.",
                "افتح المكتبة",
                NextStep.Action.OPEN_LIBRARY
            )
            stats.nodes == 0 -> NextStep(
                "ابنِ الخريطة",
                "حوّل المحتوى اللي دخّلته لخريطة عقد مترابطة بضغطة واحدة.",
                "ابنِ الخريطة",
                NextStep.Action.BUILD_MAP
            )
            stats.totalCards == 0 -> NextStep(
                "اعمل أول بطاقة",
                "بطاقة سؤال وإجابة هي أسرع طريقة تخلي المعلومة تثبت.",
                "اعمل بطاقة",
                NextStep.Action.OPEN_STUDY
            )
            stats.dueCards > 0 -> NextStep(
                "عندك ${stats.dueCards} مراجعة",
                "خد خمس دقايق وراجع اللي مستحق قبل ما تكمّل.",
                "ابدأ المراجعة",
                NextStep.Action.OPEN_STUDY
            )
            else -> NextStep(
                "كله متظبط",
                "مفيش مراجعات مستحقة. كمّل موضوع جديد أو ضيف بطاقات.",
                "افتح المكتبة",
                NextStep.Action.OPEN_LIBRARY
            )
        }
    }

    data class NextStep(
        val title: String,
        val body: String,
        val action: String,
        val kind: Action
    ) {
        enum class Action { ADD_SUBJECT, OPEN_LIBRARY, BUILD_MAP, OPEN_STUDY }
    }
}
