package io.github.vahuaer.bosshelper.xposed.helper

object JobFilterEngine {

    /** BOSS 直聘招聘者活跃状态选项（与官方列表保持一致） */
    val RECRUITER_STATUS_OPTIONS = listOf(
        "在线", "刚刚活跃", "今日活跃", "昨日活跃",
        "3日内活跃", "本周活跃", "2周内活跃",
        "1月内活跃", "2月内活跃", "3月内活跃",
        "半年前活跃", "离线"
    )

    /** BOSS 官方经验要求选项 */
    val EXPERIENCE_OPTIONS = listOf(
        "经验不限", "应届生", "1年以内", "1-3年", "3-5年", "5-10年", "10年以上"
    )

    /** BOSS 官方学历要求选项 */
    val EDUCATION_OPTIONS = listOf(
        "学历不限", "中专/中技", "高中", "大专", "本科", "硕士", "博士"
    )

    data class FilterConfig(
        val includeKeywords: List<String>,          // 1. 岗位名称包含词
        val excludeKeywords: List<String>,          // 2. 岗位名称排除词
        val detailIncludeKeywords: List<String> = emptyList(), // 3a. 岗位详情包含关键词
        val detailExcludeKeywords: List<String>,    // 3b. 岗位详情排除关键词
        val targetRegions: List<String>,            // 4. 地区
        val minSalary: Int?,                        // 5. 薪酬下限 (K)
        val maxSalary: Int?,                        // 5. 薪酬上限 (K)
        val blackCompanies: List<String>,           // 公司黑名单
        val recruiterStatuses: List<String> = emptyList(), // 招聘者活跃状态过滤（空=不限）
        val maxDailyDeliveries: Int = 30,           // 每日最大投递数（安全默认，官方上限约150）
        val minDelayMs: Long = 4000L,               // 最小随机延迟
        val maxDelayMs: Long = 9000L,               // 最大随机延迟
        val autoBackAfterGreet: Boolean = true,     // 沟通后自动返回
        val fastMode: Boolean = false,              // 极速模式：Adapter 数据直读 + 直接沟通
        val directApply: Boolean = false,           // 后端直投（调用 BOSS 内部加好友接口）
        val customGreeting: String = "",            // 自定义招呼语（留空则使用岗位卡片/BOSS 设置）
        val activeHours: String = "9-23",           // 运行时段，格式 9-23；留空不限
        val longPauseEnabled: Boolean = true,       // 每 5-8 个岗位随机长休息
        val experienceFilters: List<String> = emptyList(), // 官方经验要求过滤
        val educationFilters: List<String> = emptyList(),  // 官方学历要求过滤
        val dedupeCompany: Boolean = true,          // 同一公司只投递一次
        val deliveredCompanies: Set<String> = emptySet()   // 已投递公司本地缓存
    )

    /**
     * 列表卡片预检：在点击进入详情页之前先过滤岗位名称、公司黑名单、地区、薪资。
     */
    fun checkListCard(
        jobTitle: String,
        companyName: String,
        region: String,
        salaryText: String,
        config: FilterConfig,
        recruiterStatus: String = "",
        experience: String = "",
        education: String = ""
    ): Pair<Boolean, String> {
        return shouldApply(
            jobTitle = jobTitle,
            companyName = companyName,
            region = region,
            salaryText = salaryText,
            detailText = "",
            recruiterStatus = recruiterStatus,
            experience = experience,
            education = education,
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
        checkDetail: Boolean = true,
        recruiterStatus: String = "",
        experience: String = "",
        education: String = ""
    ): Pair<Boolean, String> {
        val safeRegion = sanitizeRegion(region)
        // 1. 公司黑名单检查
        if (companyName.isNotBlank()) {
            val hitBlack = config.blackCompanies.firstOrNull {
                it.isNotBlank() && companyName.contains(it, ignoreCase = true)
            }
            if (hitBlack != null) {
                return false to "命中公司黑名单($hitBlack): $companyName"
            }
            if (config.dedupeCompany) {
                val delivered = config.deliveredCompanies.firstOrNull {
                    it.isNotBlank() && (companyName.contains(it, ignoreCase = true) || it.contains(companyName, ignoreCase = true))
                }
                if (delivered != null) {
                    return false to "已投递过该公司($companyName)"
                }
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

        // 4. 地区匹配检查（支持“输入省份 -> 匹配其下辖城市”，如输入“四川”可匹配“成都”）
        if (config.targetRegions.isNotEmpty() && safeRegion.isNotBlank()) {
            val hitRegion = config.targetRegions.any { matchesRegion(it, safeRegion) }
            if (!hitRegion) {
                return false to "地区不匹配($safeRegion)"
            }
        }

        // 4.5 招聘者活跃状态过滤（未识别到状态时默认放行，避免误杀）
        if (config.recruiterStatuses.isNotEmpty() && recruiterStatus.isNotBlank()) {
            val normalizedStatus = recruiterStatus.replace(" ", "").replace("·", "")
            val hitStatus = config.recruiterStatuses.any { selected ->
                val s = selected.trim().replace(" ", "")
                s.isNotEmpty() && (normalizedStatus.contains(s) || s.contains(normalizedStatus))
            }
            if (!hitStatus) {
                return false to "招聘者状态不符($recruiterStatus)"
            }
        }

        // 4.6 BOSS 官方经验要求过滤
        if (config.experienceFilters.isNotEmpty() && experience.isNotBlank()) {
            if (!matchesRequirement(config.experienceFilters, experience)) {
                return false to "经验要求不符($experience)"
            }
        }

        // 4.7 BOSS 官方学历要求过滤
        if (config.educationFilters.isNotEmpty() && education.isNotBlank()) {
            if (!matchesRequirement(config.educationFilters, education)) {
                return false to "学历要求不符($education)"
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
     * 地区匹配：
     * - 直接包含（如输入“成都”，岗位地区“成都·武侯区”）
     * - 输入省份时，匹配其下辖地级市（如输入“四川”，岗位地区“成都”）
     * - 岗位地区为“全国”时视为匹配
     */
    fun matchesRegion(targetRegion: String, jobRegion: String): Boolean {
        val t = targetRegion.trim()
        val job = jobRegion.trim()
        if (t.isEmpty() || job.isEmpty()) return true
        if (t == "全国" || t == "不限") return true
        if (job.contains("全国")) return true
        if (job.contains(t, ignoreCase = true)) return true

        val province = normalizeProvince(t)
        if (province.isNotEmpty() && job.contains(province, ignoreCase = true)) return true

        val cities = PROVINCE_CITY_MAP[province] ?: PROVINCE_CITY_MAP[t]
        if (!cities.isNullOrEmpty()) {
            return cities.any { city -> job.contains(city, ignoreCase = true) }
        }
        return false
    }

    /**
     * 清洗地区文本：招聘者信息（姓名 · 招聘者）不是地区，必须剔除，
     * 否则会出现“地区不匹配(崔雨萌 · 招聘者)”导致所有岗位被跳过。
     */
    private fun sanitizeRegion(raw: String): String {
        if (raw.isBlank()) return ""
        val r = raw.trim()
        if (r.contains("招聘者") || r.contains("招聘官") || r.contains("BOSS") ||
            r.contains("HR", ignoreCase = true) || r.contains("人事") ||
            r.contains("先生") || r.contains("女士") || r.contains("小姐")
        ) {
            return ""
        }
        return r
    }

    private fun normalizeProvince(raw: String): String {
        var s = raw.trim()
        s = s.removeSuffix("特别行政区")
        s = s.removeSuffix("自治区")
        s = s.removeSuffix("省")
        s = s.removeSuffix("市")
        s = s.replace("壮族", "").replace("回族", "").replace("维吾尔", "")
        return s
    }

    /**
     * 省级行政区 -> 主要地级市/州，用于“输入省份匹配下辖城市”
     */
    private val PROVINCE_CITY_MAP: Map<String, List<String>> = mapOf(
        "北京" to listOf("北京"),
        "天津" to listOf("天津"),
        "上海" to listOf("上海"),
        "重庆" to listOf("重庆"),
        "河北" to listOf(
            "石家庄", "唐山", "秦皇岛", "邯郸", "邢台", "保定", "张家口", "承德", "沧州", "廊坊", "衡水"
        ),
        "山西" to listOf(
            "太原", "大同", "阳泉", "长治", "晋城", "朔州", "晋中", "运城", "忻州", "临汾", "吕梁"
        ),
        "内蒙古" to listOf(
            "呼和浩特", "包头", "乌海", "赤峰", "通辽", "鄂尔多斯", "呼伦贝尔",
            "巴彦淖尔", "乌兰察布", "兴安盟", "锡林郭勒", "阿拉善"
        ),
        "辽宁" to listOf(
            "沈阳", "大连", "鞍山", "抚顺", "本溪", "丹东", "锦州", "营口",
            "阜新", "辽阳", "盘锦", "铁岭", "朝阳", "葫芦岛"
        ),
        "吉林" to listOf(
            "长春", "吉林", "四平", "辽源", "通化", "白山", "松原", "白城", "延边"
        ),
        "黑龙江" to listOf(
            "哈尔滨", "齐齐哈尔", "鸡西", "鹤岗", "双鸭山", "大庆", "伊春",
            "佳木斯", "七台河", "牡丹江", "黑河", "绥化", "大兴安岭"
        ),
        "江苏" to listOf(
            "南京", "无锡", "徐州", "常州", "苏州", "南通", "连云港",
            "淮安", "盐城", "扬州", "镇江", "泰州", "宿迁"
        ),
        "浙江" to listOf(
            "杭州", "宁波", "温州", "嘉兴", "湖州", "绍兴", "金华", "衢州", "舟山", "台州", "丽水"
        ),
        "安徽" to listOf(
            "合肥", "芜湖", "蚌埠", "淮南", "马鞍山", "淮北", "铜陵", "安庆",
            "黄山", "滁州", "阜阳", "宿州", "六安", "亳州", "池州", "宣城"
        ),
        "福建" to listOf(
            "福州", "厦门", "莆田", "三明", "泉州", "漳州", "南平", "龙岩", "宁德"
        ),
        "江西" to listOf(
            "南昌", "景德镇", "萍乡", "九江", "新余", "鹰潭", "赣州", "吉安", "宜春", "抚州", "上饶"
        ),
        "山东" to listOf(
            "济南", "青岛", "淄博", "枣庄", "东营", "烟台", "潍坊", "济宁",
            "泰安", "威海", "日照", "临沂", "德州", "聊城", "滨州", "菏泽"
        ),
        "河南" to listOf(
            "郑州", "开封", "洛阳", "平顶山", "安阳", "鹤壁", "新乡", "焦作",
            "濮阳", "许昌", "漯河", "三门峡", "南阳", "商丘", "信阳", "周口", "驻马店", "济源"
        ),
        "湖北" to listOf(
            "武汉", "黄石", "十堰", "宜昌", "襄阳", "鄂州", "荆门", "孝感",
            "荆州", "黄冈", "咸宁", "随州", "恩施", "仙桃", "潜江", "天门", "神农架"
        ),
        "湖南" to listOf(
            "长沙", "株洲", "湘潭", "衡阳", "邵阳", "岳阳", "常德", "张家界",
            "益阳", "郴州", "永州", "怀化", "娄底", "湘西"
        ),
        "广东" to listOf(
            "广州", "韶关", "深圳", "珠海", "汕头", "佛山", "江门", "湛江",
            "茂名", "肇庆", "惠州", "梅州", "汕尾", "河源", "阳江", "清远",
            "东莞", "中山", "潮州", "揭阳", "云浮"
        ),
        "广西" to listOf(
            "南宁", "柳州", "桂林", "梧州", "北海", "防城港", "钦州",
            "贵港", "玉林", "百色", "贺州", "河池", "来宾", "崇左"
        ),
        "海南" to listOf("海口", "三亚", "三沙", "儋州"),
        "四川" to listOf(
            "成都", "自贡", "攀枝花", "泸州", "德阳", "绵阳", "广元", "遂宁",
            "内江", "乐山", "南充", "眉山", "宜宾", "广安", "达州", "雅安",
            "巴中", "资阳", "阿坝", "甘孜", "凉山"
        ),
        "贵州" to listOf(
            "贵阳", "六盘水", "遵义", "安顺", "毕节", "铜仁", "黔西南", "黔东南", "黔南"
        ),
        "云南" to listOf(
            "昆明", "曲靖", "玉溪", "保山", "昭通", "丽江", "普洱", "临沧",
            "楚雄", "红河", "文山", "西双版纳", "大理", "德宏", "怒江", "迪庆"
        ),
        "西藏" to listOf("拉萨", "日喀则", "昌都", "林芝", "山南", "那曲", "阿里"),
        "陕西" to listOf(
            "西安", "铜川", "宝鸡", "咸阳", "渭南", "延安", "汉中", "榆林", "安康", "商洛"
        ),
        "甘肃" to listOf(
            "兰州", "嘉峪关", "金昌", "白银", "天水", "武威", "张掖",
            "平凉", "酒泉", "庆阳", "定西", "陇南", "临夏", "甘南"
        ),
        "青海" to listOf("西宁", "海东", "海北", "黄南", "海南", "果洛", "玉树", "海西"),
        "宁夏" to listOf("银川", "石嘴山", "吴忠", "固原", "中卫"),
        "新疆" to listOf(
            "乌鲁木齐", "克拉玛依", "吐鲁番", "哈密", "昌吉", "博尔塔拉",
            "巴音郭楞", "阿克苏", "克孜勒苏", "喀什", "和田", "伊犁",
            "塔城", "阿勒泰", "石河子"
        ),
        "香港" to listOf("香港"),
        "澳门" to listOf("澳门"),
        "台湾" to listOf("台北", "新北", "桃园", "台中", "台南", "高雄", "新竹", "基隆", "嘉义")
    )

    /**
     * 匹配 BOSS 官方经验/学历要求文本。
     * 例：选择「3-5年」可匹配「3-5年」；选择「经验不限」仅匹配含「不限」的文本。
     * 未识别到要求文本时由调用方跳过校验。
     */
    fun matchesRequirement(filters: List<String>, value: String): Boolean {
        if (filters.isEmpty() || value.isBlank()) return true
        val v = value.replace(" ", "").replace("·", "")
        return filters.any { raw ->
            val f = raw.trim().replace(" ", "")
            if (f.isEmpty()) return@any false
            if (f.contains("不限")) {
                v.contains("不限") || v.contains("经验不限") || v.contains("学历不限")
            } else if (f == "应届生") {
                v.contains("应届") || v.contains("在校") || v.contains("实习")
            } else if (f == "1年以内") {
                v.contains("1年以内") || v.contains("一年以内") || v.contains("无经验")
            } else {
                v.contains(f) || f.contains(v)
            }
        }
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
