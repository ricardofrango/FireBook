package com.ricardofrango.firebook.reports.pdf

import java.io.File

/** Writes a sample report to the path given, for `./gradlew :server:renderSampleReport`. */
fun main(args: Array<String>) {
    val output = File(args.single())
    output.parentFile.mkdirs()
    output.writeBytes(ReportRenderer().render(sampleSnapshot(rows = 23), leadSignature = null))
    println("Sample report: ${output.absolutePath}")
}
