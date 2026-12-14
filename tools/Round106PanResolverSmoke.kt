package com.toolbox.allinone.filetools.panresolver

/** Compatibility smoke retained from Round106; canonical cases are maintained in Round107. */
fun main() {
    val cases = listOf(
        "https://pan.quark.cn/s/abc" to PanPlatform.QUARK,
        "https://drive.uc.cn/s/abc" to PanPlatform.UC,
        "https://pan.xunlei.com/s/abc_123" to PanPlatform.XUNLEI,
        "https://pan.baidu.com/s/1abc" to PanPlatform.BAIDU,
        "https://yun.139.com/shareweb/#/w/i/abc" to PanPlatform.C139,
        "https://www.123pan.com/s/2785Vv-T4Ded" to PanPlatform.PAN123,
        "https://115.com/s/sw12345678?password=Ab12" to PanPlatform.PAN115,
        "https://www.guangyapan.com/s/abc" to PanPlatform.GUANGYA,
        "https://abc.ilanzou.com/s/abc" to PanPlatform.ILANZOU,
        "https://abc.lanzou.com/iABC123" to PanPlatform.LANZOU,
    )
    cases.forEach { (url, expected) ->
        check(PanShareDetector.detect(url)?.platform == expected) { "canonical parser mismatch: $url" }
    }
    check(PanShareDetector.detect("https://www.123pan.com/s/abc") == null)
    val link = YunXCompanionContract.buildResolveUri("https://pan.quark.cn/s/abc", "a+b")
    check(link.contains("pwd=a%2Bb"))
    println("Round106 compatibility smoke PASS: ${cases.size} valid platforms + false-positive guard + URI encoding")
}
