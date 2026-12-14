package com.toolbox.allinone.filetools.cloudlan

import java.io.ByteArrayInputStream

fun main() {
    val abc = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    val changed = "cb8379ac2098aa165029e3938a51da0bcecfc008fd6795f401178647f96c5b34"
    check(CloudLanDownloadSha256Guard.sha256(ByteArrayInputStream("abc".toByteArray())) == abc)
    CloudLanDownloadSha256Guard.validate(abc, abc)
    check(runCatching { CloudLanDownloadSha256Guard.validate(abc, changed) }.isFailure)
    check(runCatching { CloudLanDownloadSha256Guard.validate("bad", abc) }.isFailure)
    check(runCatching { CloudLanDownloadSha256Guard.validate(abc, "z".repeat(64)) }.isFailure)
    println("RESULT: 5/5 SHA-256 checks passed")
}
