import org.gradle.api.Task

/**
 * Keeps the task's outputs but drops the check itself. Consumers such as `bundle*LocalLintAar` still
 * expect the output directory to exist, so disabling the task would break them.
 */
internal fun Task.skipAarMetadataCheck() {
    actions.clear()
    doLast { outputs.files.forEach { it.mkdirs() } }
}
