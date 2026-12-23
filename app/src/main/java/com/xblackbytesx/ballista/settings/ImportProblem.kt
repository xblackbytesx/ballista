package com.xblackbytesx.ballista.settings

/** Why a picked file was refused; the screens put it into words. */
enum class ImportProblem {
    /** Not this kind of file, or damaged. */
    UNREADABLE,
    /** Written by a later version, in a format this one does not know. */
    NEWER,
}

class ImportException(val problem: ImportProblem) : Exception(problem.name)

/** The reason in a failed decode, or null when it worked. */
val Result<*>.importProblem: ImportProblem?
    get() = exceptionOrNull()?.let { (it as? ImportException)?.problem ?: ImportProblem.UNREADABLE }
