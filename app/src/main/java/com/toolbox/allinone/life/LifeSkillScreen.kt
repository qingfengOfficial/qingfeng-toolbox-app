package com.toolbox.allinone.life

import androidx.compose.runtime.Composable

/** R79：从 参考版 GitHub 开源项目清单直移的三项生活技能入口。 */
@Composable
fun LifeSkillScreen(toolId: String, onBack: () -> Unit) {
    when (toolId) {
        "ziwei" -> ZiweiScreen(onBack)
        "najia" -> NajiaScreen(onBack)
        "ingredient" -> IngredientScreen(onBack)
        else -> IngredientScreen(onBack)
    }
}