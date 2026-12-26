package com.maizll.leafcommunity.ui.theme

import org.json.JSONObject
import java.io.File

/**
 * 品牌色「唯一真值表」读取器。
 *
 * 真值表文件：tools/brand-token-expected.json
 *   生成方：tools/gen-brand-token-expected.js（直接 eval H5 mcm.js 的真实函数体，
 *   relLum / contrastRatio / mixHex / ensureContrast / ensureWhiteOnBrand 均取自 mcm.js 原文）
 *   权威副本：/root/app/leaf-community-repo/tools/brand-token-expected.json
 *
 * 设计约束（硬要求）：
 *   1. 期望值**只能**来自本文件，不得在测试里再写第二份硬编码表；
 *   2. 找不到文件 → 抛 IllegalStateException，不静默跳过、不兜底默认值；
 *   3. 文件存在但缺字段 → 抛 IllegalStateException，并指出是哪个 brand 缺哪个字段；
 *   4. hex 统一大写比较。
 *
 * 解析顺序（先命中先用）：
 *   1) 系统属性 mcm.brand.expectedFile
 *   2) 环境变量 MCM_BRAND_EXPECTED_FILE
 *   3) 相对路径 ../../tools/brand-token-expected.json（模块目录 app/ 的上一级 = 仓库根）
 *   4) 绝对路径 /root/app/leaf-community-repo/tools/brand-token-expected.json
 *   5) 绝对路径 /root/app/tools/brand-token-expected.json
 */
object BrandTruthTable {

    /** 一个品牌色的真值行。 */
    data class BrandCase(
        val brand: String,
        val vivid: String,
        val press: String,
        val soft: String,
        val text5: String,
        val text6: String,
        val onWhite: String,
        val onWhiteDeep: String,
    )

    private const val RELATIVE_PATH = "../../tools/brand-token-expected.json"
    private const val ABS_REPO_PATH = "/root/app/leaf-community-repo/tools/brand-token-expected.json"
    private const val ABS_LEGACY_PATH = "/root/app/tools/brand-token-expected.json"

    /** 本文件用到的字段；缺任意一个都要报错。 */
    private val requiredFields = listOf(
        "brand", "vivid", "press", "soft", "text5", "text6", "onWhite", "onWhiteDeep",
    )

    private fun candidates(): List<File> {
        val list = ArrayList<File>()
        System.getProperty("mcm.brand.expectedFile")?.takeIf { it.isNotBlank() }?.let { list += File(it) }
        System.getenv("MCM_BRAND_EXPECTED_FILE")?.takeIf { it.isNotBlank() }?.let { list += File(it) }
        list += File(RELATIVE_PATH)
        list += File(ABS_REPO_PATH)
        list += File(ABS_LEGACY_PATH)
        return list
    }

    /** 定位真值表文件；找不到 → IllegalStateException 并列出全部尝试过的路径。 */
    fun file(): File {
        val tried = candidates()
        for (f in tried) {
            if (f.isFile) return f
        }
        throw IllegalStateException(
            "找不到品牌色真值表 brand-token-expected.json。已尝试：" +
                tried.joinToString(" | ") { it.absolutePath },
        )
    }

    /** 读取并解析全部 case。 */
    fun cases(): List<BrandCase> {
        val f = file()
        val root = try {
            JSONObject(f.readText())
        } catch (t: Throwable) {
            throw IllegalStateException("品牌色真值表解析失败：${f.absolutePath}", t)
        }
        val arr = root.optJSONArray("cases")
            ?: throw IllegalStateException("品牌色真值表缺少 cases 数组：${f.absolutePath}")
        val out = ArrayList<BrandCase>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
                ?: throw IllegalStateException("品牌色真值表 cases[$i] 不是对象：${f.absolutePath}")
            val brand = o.optString("brand").uppercase()
            if (brand.isEmpty()) {
                throw IllegalStateException("品牌色真值表 cases[$i] 缺少 brand 字段：${f.absolutePath}")
            }
            for (field in requiredFields) {
                val v = o.optString(field).uppercase()
                if (v.isEmpty()) {
                    throw IllegalStateException(
                        "品牌色真值表缺少字段：brand=$brand 缺 $field（文件 ${f.absolutePath}）",
                    )
                }
            }
            out += BrandCase(
                brand = brand,
                vivid = o.optString("vivid").uppercase(),
                press = o.optString("press").uppercase(),
                soft = o.optString("soft").uppercase(),
                text5 = o.optString("text5").uppercase(),
                text6 = o.optString("text6").uppercase(),
                onWhite = o.optString("onWhite").uppercase(),
                onWhiteDeep = o.optString("onWhiteDeep").uppercase(),
            )
        }
        if (out.isEmpty()) {
            throw IllegalStateException("品牌色真值表 cases 为空：${f.absolutePath}")
        }
        return out
    }

    /** 取某个品牌色的真值行；不存在 → IllegalStateException。 */
    fun caseOf(brand: String): BrandCase {
        val key = brand.uppercase()
        return cases().firstOrNull { it.brand == key }
            ?: throw IllegalStateException(
                "品牌色真值表里没有 brand=$key（现有：${cases().joinToString(", ") { it.brand }}）",
            )
    }
}
