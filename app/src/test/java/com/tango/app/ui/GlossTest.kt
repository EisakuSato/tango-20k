package com.tango.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GlossTest {
    private fun shortText(ja: String): String {
        val s = Gloss.short(ja)
        return s.prefix + s.parts.joinToString(" | ") { "${it.pos ?: "-"}:${it.text}" }
    }

    @Test fun right() {
        val ja = "《形》《名詞の前にのみ用いて》【ráit】『右の』,右側の / 《形》《しばしば『Right』》(政治上)『右派の』,保守的な / 《U》《the~》『右』,右側,右方 / 《C》『右手』(right hand)"
        assertEquals("ráit", Gloss.pronunciation(ja))
        assertEquals("形:『右の』,右側の | 形:(政治上)『右派の』,保守的な | 名:『右』,右側,右方", shortText(ja))
    }

    @Test fun usAndUkPronunciation() {
        assertEquals("kəmpáilər", Gloss.pronunciation("《C》【kəmpáilər | 英kəmpáilə】編集者"))
        assertEquals("ə; 強 éi", Gloss.pronunciation("《冠》【ə; 強 éi】(不特定の)一つの,ある"))
    }

    @Test fun emptySenseIsSkipped() {
        val ja = "《前》《具体的な場所,位置》【ín】 / 《前》…『の中に』(『で』) / 《前》…『において』,…で / 《前》(乗り物)『に乗って』"
        assertEquals("前:…『の中に』(『で』) | 前:…『において』,…で | 前:(乗り物)『に乗って』", shortText(ja))
    }

    @Test fun derivedPrefixKept() {
        val ja = "〔expectの変化形〕《他》【ikspékt】…を『予期する』,予想する / 《他》(当然のこととして)…を要求する"
        assertEquals("〔expectの変化形〕動:…を『予期する』,予想する | 動:(当然のこととして)…を要求する", shortText(ja))
    }

    @Test fun englishParenthesesRemoved() {
        val ja = "《C》【ɔ́ːfisər | 英ɔ́fisə】『公務員』,役人 / 《C》警官,巡査(policeman)"
        assertEquals("名:『公務員』,役人 | 名:警官,巡査", shortText(ja))
    }

    @Test fun nestedNotesRemoved() {
        val ja = "《他》【láik】…を『好む』,が好きである / 《他》《しばしば否定文で,またwould,《英》shouldと共に用いて》…を望む,…したい"
        assertEquals("動:…を『好む』,が好きである | 動:…を望む,…したい", shortText(ja))
    }

    @Test fun simple() {
        assertEquals("名:ウェブサイト", shortText("《名》ウェブサイト"))
        assertEquals("副:(否定文・疑問文で)もはや,今では(…ない)", shortText("《副》(否定文・疑問文で)もはや,今では(…ない)"))
    }
}
