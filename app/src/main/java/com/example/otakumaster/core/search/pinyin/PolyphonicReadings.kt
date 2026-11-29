package com.example.otakumaster.core.search.pinyin

/** 有限常见候选读音：不展开词组组合，不声称完整多音字词典。 */
object PolyphonicReadings {
    private val readings = mapOf(
        '重'.code to listOf("chong", "zhong"),
        '长'.code to listOf("chang", "zhang"), '長'.code to listOf("chang", "zhang"),
        '行'.code to listOf("xing", "hang"),
        '乐'.code to listOf("le", "yue"), '樂'.code to listOf("le", "yue"),
        '朝'.code to listOf("chao", "zhao"),
        '还'.code to listOf("hai", "huan"), '還'.code to listOf("hai", "huan"),
        '觉'.code to listOf("jue", "jiao"), '覺'.code to listOf("jue", "jiao"),
        '数'.code to listOf("shu", "shuo"), '數'.code to listOf("shu", "shuo"),
        '藏'.code to listOf("cang", "zang"),
        '难'.code to listOf("nan"), '難'.code to listOf("nan"),
        '地'.code to listOf("di", "de"), '得'.code to listOf("de", "dei"),
        '的'.code to listOf("de", "di"), '了'.code to listOf("le", "liao"),
        '着'.code to listOf("zhe", "zhao", "zhuo"), '著'.code to listOf("zhu", "zhe", "zhao", "zhuo"),
        '为'.code to listOf("wei"), '都'.code to listOf("dou", "du"),
        '好'.code to listOf("hao"), '空'.code to listOf("kong"),
        '单'.code to listOf("dan", "shan", "chan"), '單'.code to listOf("dan", "shan", "chan"),
        '解'.code to listOf("jie", "xie"), '柏'.code to listOf("bai", "bo"),
        '曾'.code to listOf("ceng", "zeng"), '谁'.code to listOf("shei", "shui"), '誰'.code to listOf("shei", "shui"),
        '薄'.code to listOf("bo", "bao"), '弹'.code to listOf("dan", "tan"), '彈'.code to listOf("dan", "tan"),
        '传'.code to listOf("chuan", "zhuan"), '傳'.code to listOf("chuan", "zhuan"),
        '调'.code to listOf("tiao", "diao"), '調'.code to listOf("tiao", "diao"),
        '角'.code to listOf("jiao", "jue"), '血'.code to listOf("xue", "xie"),
        '恶'.code to listOf("e", "wu"), '惡'.code to listOf("e", "wu"),
        '露'.code to listOf("lu", "lou"), '落'.code to listOf("luo", "la", "lao"),
        '强'.code to listOf("qiang", "jiang"), '強'.code to listOf("qiang", "jiang"),
        '降'.code to listOf("jiang", "xiang"), '相'.code to listOf("xiang"),
        '参'.code to listOf("can", "shen", "cen"), '參'.code to listOf("can", "shen", "cen"),
        '差'.code to listOf("cha", "chai", "ci"), '和'.code to listOf("he", "huo", "hu"),
        '划'.code to listOf("hua"), '系'.code to listOf("xi", "ji"),
        '间'.code to listOf("jian"), '間'.code to listOf("jian")
    )
    fun of(codePoint: Int): List<String> = readings[codePoint].orEmpty()
}
