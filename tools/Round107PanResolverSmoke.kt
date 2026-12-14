package com.toolbox.allinone.filetools.panresolver

import android.content.Intent
import com.yunx.app.util.DeepLinks

fun main() {
    val cases = listOf(
        "https://pan.quark.cn/s/abc" to PanPlatform.QUARK,
        "https://drive.uc.cn/s/abc" to PanPlatform.UC,
        "https://pan.xunlei.com/s/abc_123" to PanPlatform.XUNLEI,
        "https://pan.baidu.com/s/1abc" to PanPlatform.BAIDU,
        "https://yun.139.com/shareweb/#/w/i/abc" to PanPlatform.C139,
        "https://www.123pan.com/s/2785Vv-T4Ded" to PanPlatform.PAN123,
        "https://www.123865.com/s/2785Vv-T4Ded" to PanPlatform.PAN123,
        "https://123.share.123pan.cn/123pan/2785Vv-T4Ded" to PanPlatform.PAN123,
        "https://www.123pan.cn/api/srr?sk=2785Vv-T4Ded&st=s" to PanPlatform.PAN123,
        "https://115.com/s/sw12345678?password=Ab12" to PanPlatform.PAN115,
        "https://www.guangyapan.com/s/share_123" to PanPlatform.GUANGYA,
        "https://abc.ilanzou.com/s/share123" to PanPlatform.ILANZOU,
        "https://abc.lanzou.com/iABC123" to PanPlatform.LANZOU,
        "https://abc.lanzn.com/iXnuF4c8sqmb" to PanPlatform.LANZOU,
    )

    cases.forEach { (input, expected) ->
        val actual = PanShareDetector.detect(input)?.platform
        check(actual == expected) { "$input expected=$expected actual=$actual" }
    }

    val textCode = PanShareDetector.detect("分享链接：https://pan.quark.cn/s/abc 提取码：Ab12")
    check(textCode?.extractionCode == "Ab12") { "text extraction code was not preserved: $textCode" }

    val queryCode = PanShareDetector.detect("https://pan.baidu.com/s/1abc?pwd=AB12")
    check(queryCode?.extractionCode == "AB12") { "query extraction code was not preserved: $queryCode" }

    // Detection must follow YunX's parser: do not advertise invalid share IDs as supported.
    check(PanShareDetector.detect("https://www.123pan.com/s/abc") == null)
    check(PanShareDetector.detect("https://pan.baidu.com/s/not-a-valid-surl") == null)
    check(PanShareDetector.detect("https://example.invalid/s/abc") == null)

    val deepLink = YunXCompanionContract.buildResolveUri("https://pan.quark.cn/s/abc?x=1", "a+b")
    check(deepLink.startsWith("yunx://resolve?url="))
    check(deepLink.contains("pwd=a%2Bb"))

    val quarkOverride = YunXCompanionContract.buildResolveUri(
        "https://pan.quark.cn/s/abc?x=1&pwd=OLD1",
        "NEW2"
    )
    val quarkResolved = DeepLinks.textFrom(Intent.ACTION_VIEW, quarkOverride, null).orEmpty()
    check("x=1" in quarkResolved && "pwd=NEW2" in quarkResolved && "OLD1" !in quarkResolved) {
        "manual Quark extraction code did not replace the old URL code: $quarkResolved"
    }

    val pan115Override = YunXCompanionContract.buildResolveUri(
        "https://115.com/s/sw12345678?password=OLD1",
        "NEW2"
    )
    val pan115Resolved = DeepLinks.textFrom(Intent.ACTION_VIEW, pan115Override, null).orEmpty()
    check("password=NEW2" in pan115Resolved && "OLD1" !in pan115Resolved) {
        "manual 115 extraction code did not replace the old password: $pan115Resolved"
    }

    // Malformed percent-encoding in an unrelated query key must not crash deep-link handling.
    val malformedQueryLink = "yunx://resolve?url=" +
        java.net.URLEncoder.encode("https://pan.quark.cn/s/abc?x=%ZZ&%70wd=OLD1", "UTF-8") +
        "&pwd=NEW2"
    val malformedResolved = DeepLinks.textFrom(Intent.ACTION_VIEW, malformedQueryLink, null).orEmpty()
    check("x=%ZZ" in malformedResolved && "pwd=NEW2" in malformedResolved && "OLD1" !in malformedResolved) {
        "malformed unrelated query key broke extraction-code override: $malformedResolved"
    }

    val trailingCopy = DeepLinks.textFrom(
        Intent.ACTION_VIEW,
        YunXCompanionContract.buildResolveUri("转存提醒：https://pan.quark.cn/s/abc?pwd=OLD1 后面还有说明", "NEW2"),
        null
    ).orEmpty()
    check("pwd=NEW2" in trailingCopy && trailingCopy.endsWith(" 后面还有说明")) {
        "text after the share URL was not preserved: $trailingCopy"
    }

    println("Round107 YunX parser handoff smoke PASS: ${cases.size} canonical source formats, extraction codes, false-positive guards, malformed-query resilience, trailing-text preservation and deep-link encoding")
}
