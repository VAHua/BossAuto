package io.github.vahuaer.bosshelper.xposed.helper

object JobFilterEngine {

    data class FilterConfig(
        val includeKeywords: List<String>,          // 1. 岗位名称包含词
        val excludeKeywords: List<String>,          // 2. 岗位名称排除词
        val detailIncludeKeywords: List<String> = emptyList(), // 3a. 岗位详情包含关键词
        val detailExcludeKeywords: List<String>,    // 3b. 岗位详情排除关键词
        val targetRegions: List<String>,            // 4. 地区
        val minSalary: Int?,                        // 5. 薪酬下限 (K)
        val maxSalary: Int?,                        // 5. 薪酬上限 (K)
        val blackCompanies: List<String>,           // 公司黑名单
        val maxDailyDeliveries: Int = 150,          // 每日最大投递数 (BOSS官方上限约150)
        val minDelayMs: Long = 2500L,               // 最小随机延迟
        val maxDelayMs: Long = 5000L,               // 最大随机延迟
        val autoBackAfterGreet: Boolean = true      // 沟通后自动返回
    )

    /**
     * 列表卡片预检：在点击进入详情页之前先过滤岗位名称、公司黑名单、地区、薪资。
     */
    fun checkListCard(
        jobTitle: String,
        companyName: String,
        region: String,
        salaryText: String,
        config: FilterConfig
    ): Pair<Boolean, String> {
        return shouldApply(
            jobTitle = jobTitle,
            companyName = companyName,
            region = region,
            salaryText = salaryText,
            detailText = "",
            config = config,
            checkDetail = false
        )
    }

    /**
     * 完整过滤判断（支持列表阶段与详情页阶段）
     */
    fun shouldApply(
        jobTitle: String,
        companyName: String,
        region: String,
        salaryText: String,
        detailText: String,
        config: FilterConfig,
        checkDetail: Boolean = true
    ): Pair<Boolean, String> {
        // 1. 公司黑名单检查
        if (companyName.isNotBlank()) {
            val hitBlack = config.blackCompanies.firstOrNull {
                it.isNotBlank() && companyName.contains(it, ignoreCase = true)
            }
            if (hitBlack != null) {
                return false to "命中公司黑名单($hitBlack): $companyName"
            }
        }

        // 2. 岗位名称排除词检查 (优先排除)
        if (jobTitle.isNotBlank()) {
            val hitExclude = config.excludeKeywords.firstOrNull {
                it.isNotBlank() && jobTitle.contains(it, ignoreCase = true)
            }
            if (hitExclude != null) {
                return false to "岗位名称含排除词[$hitExclude]: $jobTitle"
            }
        }

        // 3. 岗位名称包含词检查
        if (config.includeKeywords.isNotEmpty() && jobTitle.isNotBlank()) {
            val hitInclude = config.includeKeywords.any {
                it.isNotBlank() && jobTitle.contains(it, ignoreCase = true)
            }
            if (!hitInclude) {
                return false to "岗位名称未包含目标词: $jobTitle"
            }
        }

        // 4. 地区匹配检查
        if (config.targetRegions.isNotEmpty() && region.isNotBlank()) {
            val hitRegion = config.targetRegions.any {
                it.isNotBlank() && region.contains(it, ignoreCase = true)
            }
            if (!hitRegion) {
                return false to "地区不匹配($region)"
            }
        }

        // 5. 薪酬区间匹配检查
        if (config.minSalary != null || config.maxSalary != null) {
            val salaryRange = parseSalaryInK(salaryText)
            if (salaryRange != null) {
                val (jobMinK, jobMaxK) = salaryRange
                val minLimit = config.minSalary
                val maxLimit = config.maxSalary

                if (minLimit != null && maxLimit != null) {
                    // 同时设置了下限和上限：要求岗位薪资区间与目标区间有交集，且岗位最高薪不低于下限、最低薪不高于上限
                    if (jobMaxK < minLimit) {
                        return false to "薪资低于下限(${salaryText} < ${minLimit}K)"
                    }
                    if (jobMinK > maxLimit) {
                        return false to "薪资高于上限(${salaryText} > ${maxLimit}K)"
                    }
                } else if (minLimit != null) {
                    // 只填下限：下限之上所有（岗位薪资上限 >= 下限）
                    if (jobMaxK < minLimit) {
                        return false to "薪资低于下限(${salaryText} < ${minLimit}K)"
                    }
                } else if (maxLimit != null) {
                    // 只填上限：上限之下所有（岗位薪资下限 <= 上限）
                    if (jobMinK > maxLimit) {
                        return false to "薪资高于上限(${salaryText} > ${maxLimit}K)"
                    }
                }
            }
        }

        // 6. 详情页关键词检查
        if (checkDetail && detailText.isNotBlank()) {
            val hitDetailExclude = config.detailExcludeKeywords.firstOrNull {
                it.isNotBlank() && detailText.contains(it, ignoreCase = true)
            }
            if (hitDetailExclude != null) {
                return false to "岗位详情含排除词[$hitDetailExclude]"
            }

            if (config.detailIncludeKeywords.isNotEmpty()) {
                val hitDetailInclude = config.detailIncludeKeywords.any {
                    it.isNotBlank() && detailText.contains(it, ignoreCase = true)
                }
                if (!hitDetailInclude) {
                    return false to "岗位详情未包含要求关键词"
                }
            }
        }

        return true to "匹配通过"
    }

    /**
     * 解析 BOSS 直聘薪资文本，统一折算为月薪 K (千元/月) 的 [下限, 上限]
     * 支持格式：
     * - "15-25K" / "15-25K·14薪" / "15k-25k"
     * - "20K"
     * - "2-4万" / "1.5-3W"
     * - "200-300元/天" (按 21.75 工作日换算为 K)
     */
    fun parseSalaryInK(text: String): Pair<Int, Int>? {
        if (text.isBlank() || text.contains("面议")) return null
        val normalized = text.uppercase()

        // 1. 匹配 "15-25K" 或 "15K-25K"
        Regex("(\\d+(?:\\.\\d+)?)\\s*[K]?\\s*[-~至]\\s*(\\d+(?:\\.\\d+)?)\\s*K").find(normalized)?.let { m ->
            val min = m.groupValues[1].toDoubleOrNull()?.toInt() ?: return null
            val max = m.groupValues[2].toDoubleOrNull()?.toInt() ?: return null
            return min to max
        }

        // 2. 匹配 "1.5-3万" 或 "1.5-3W"
        Regex("(\\d+(?:\\.\\d+)?)\\s*[-~至]\\s*(\\d+(?:\\.\\d+)?)\\s*[万W]").find(normalized)?.let { m ->
            val min = ((m.groupValues[1].toDoubleOrNull() ?: return null) * 10).toInt()
            val max = ((m.groupValues[2].toDoubleOrNull() ?: return null) * 10).toInt()
            return min to max
        }

        // 3. 匹配日薪 "200-300元/天"
        Regex("(\\d+)\\s*[-~至]\\s*(\\d+)\\s*元/天").find(normalized)?.let { m ->
            val minDay = m.groupValues[1].toDoubleOrNull() ?: return null
            val maxDay = m.groupValues[2].toDoubleOrNull() ?: return null
            val minK = ((minDay * 22) / 1000.0).toInt()
            val maxK = ((maxDay * 22) / 1000.0).toInt()
            return minK to maxK
        }

        // 4. 匹配单值 "20K"
        Regex("(\\d+(?:\\.\\d+)?)\\s*K").find(normalized)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull()?.toInt() ?: return null
            return v to v
        }

        return null
    }
}
