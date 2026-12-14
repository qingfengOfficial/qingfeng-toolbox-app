package com.toolbox.allinone.infrared

data class IrBrandTemplate(
    val brand: String,
    val categories: List<String>,
    val searchHint: String = "",
)

/**
 * 品牌模板只负责把在线码库搜索条件预填好，不伪造不存在的红外原始码。
 * 点击模板后进入在线码库，可直接导入真实型号。
 */
object IrBrandTemplates {
    val tv = listOf(
        IrBrandTemplate("小米", listOf("TV", "Projector"), "Xiaomi"),
        IrBrandTemplate("红米", listOf("TV"), "Redmi"),
        IrBrandTemplate("海信", listOf("TV"), "Hisense"),
        IrBrandTemplate("TCL", listOf("TV"), "TCL"),
        IrBrandTemplate("创维", listOf("TV"), "Skyworth"),
        IrBrandTemplate("长虹", listOf("TV"), "Changhong"),
        IrBrandTemplate("康佳", listOf("TV"), "Konka"),
        IrBrandTemplate("索尼", listOf("TV"), "Sony"),
        IrBrandTemplate("三星", listOf("TV"), "Samsung"),
        IrBrandTemplate("LG", listOf("TV"), "LG"),
    )
    val ac = listOf(
        IrBrandTemplate("格力", listOf("AC"), "Gree"),
        IrBrandTemplate("美的", listOf("AC"), "Midea"),
        IrBrandTemplate("海尔", listOf("AC"), "Haier"),
        IrBrandTemplate("大金", listOf("AC"), "Daikin"),
        IrBrandTemplate("奥克斯", listOf("AC"), "Aux"),
        IrBrandTemplate("松下", listOf("AC"), "Panasonic"),
    )
    val home = listOf(
        IrBrandTemplate("飞利浦", listOf("TV", "Light"), "Philips"),
        IrBrandTemplate("联想", listOf("Projector"), "Lenovo"),
        IrBrandTemplate("极米", listOf("Projector"), "XGIMI"),
    )
    val all = tv + ac + home
}
