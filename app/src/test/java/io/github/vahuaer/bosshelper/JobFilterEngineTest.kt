package io.github.vahuaer.bosshelper

import io.github.vahuaer.bosshelper.xposed.helper.JobFilterEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JobFilterEngineTest {

    private fun baseConfig(
        include: List<String> = emptyList(),
        exclude: List<String> = emptyList(),
        detailExclude: List<String> = emptyList(),
        detailInclude: List<String> = emptyList(),
        regions: List<String> = emptyList(),
        minSalary: Int? = null,
        maxSalary: Int? = null,
        blackCompanies: List<String> = emptyList()
    ) = JobFilterEngine.FilterConfig(
        includeKeywords = include,
        excludeKeywords = exclude,
        detailIncludeKeywords = detailInclude,
        detailExcludeKeywords = detailExclude,
        targetRegions = regions,
        minSalary = minSalary,
        maxSalary = maxSalary,
        blackCompanies = blackCompanies
    )

    @Test
    fun `province matches its cities`() {
        assertTrue(JobFilterEngine.matchesRegion("四川", "成都·武侯区"))
        assertTrue(JobFilterEngine.matchesRegion("四川省", "绵阳"))
        assertTrue(JobFilterEngine.matchesRegion("广东", "深圳·南山区"))
        assertTrue(JobFilterEngine.matchesRegion("广东", "东莞"))
        assertTrue(JobFilterEngine.matchesRegion("北京", "北京·海淀区"))
        assertTrue(JobFilterEngine.matchesRegion("全国", "上海"))
    }

    @Test
    fun `city matches province style region text`() {
        assertTrue(JobFilterEngine.matchesRegion("成都", "四川·成都"))
        assertTrue(JobFilterEngine.matchesRegion("杭州市", "杭州·西湖区"))
    }

    @Test
    fun `unrelated regions do not match`() {
        assertFalse(JobFilterEngine.matchesRegion("四川", "上海·浦东新区"))
        assertFalse(JobFilterEngine.matchesRegion("广东", "北京"))
    }

    @Test
    fun `empty region config passes`() {
        assertTrue(JobFilterEngine.matchesRegion("", "上海"))
        assertTrue(JobFilterEngine.matchesRegion("四川", ""))
    }

    @Test
    fun `salary parsing supports common formats`() {
        assertEquals(15 to 25, JobFilterEngine.parseSalaryInK("15-25K·14薪"))
        assertEquals(20 to 20, JobFilterEngine.parseSalaryInK("20K"))
        assertEquals(15 to 30, JobFilterEngine.parseSalaryInK("1.5-3万"))
        assertEquals(null, JobFilterEngine.parseSalaryInK("面议"))
    }

    @Test
    fun `title filters work`() {
        val config = baseConfig(
            include = listOf("Android", "Kotlin"),
            exclude = listOf("外包", "销售")
        )
        assertTrue(
            JobFilterEngine.shouldApply(
                jobTitle = "高级 Android 开发",
                companyName = "某科技公司",
                region = "成都",
                salaryText = "15-25K",
                detailText = "",
                config = config,
                checkDetail = false
            ).first
        )
        assertFalse(
            JobFilterEngine.shouldApply(
                jobTitle = "Android 外包岗",
                companyName = "某科技公司",
                region = "成都",
                salaryText = "15-25K",
                detailText = "",
                config = config,
                checkDetail = false
            ).first
        )
        assertFalse(
            JobFilterEngine.shouldApply(
                jobTitle = "iOS 开发",
                companyName = "某科技公司",
                region = "成都",
                salaryText = "15-25K",
                detailText = "",
                config = config,
                checkDetail = false
            ).first
        )
    }

    @Test
    fun `recruiter text is never treated as region`() {
        val config = baseConfig(regions = listOf("成都"))
        val (passed, _) = JobFilterEngine.shouldApply(
            jobTitle = "UI自动化测试工程师",
            companyName = "美钛技术服务",
            region = "崔雨萌 · 招聘者",
            salaryText = "1.5-2.2万元",
            detailText = "",
            config = config,
            checkDetail = false
        )
        assertTrue(passed)
    }

    @Test
    fun `recruiter status filter works`() {
        val config = baseConfig(regions = listOf("四川")).copy(
            recruiterStatuses = listOf("在线", "今日活跃")
        )

        assertTrue(
            JobFilterEngine.shouldApply(
                "Android", "公司", "成都·武侯区", "15-25K", "", config,
                checkDetail = false, recruiterStatus = "今日活跃"
            ).first
        )
        assertTrue(
            JobFilterEngine.shouldApply(
                "Android", "公司", "成都·武侯区", "15-25K", "", config,
                checkDetail = false, recruiterStatus = "在线"
            ).first
        )
        assertFalse(
            JobFilterEngine.shouldApply(
                "Android", "公司", "成都·武侯区", "15-25K", "", config,
                checkDetail = false, recruiterStatus = "半年前活跃"
            ).first
        )
        // 未识别到状态时默认放行
        assertTrue(
            JobFilterEngine.shouldApply(
                "Android", "公司", "成都·武侯区", "15-25K", "", config,
                checkDetail = false, recruiterStatus = ""
            ).first
        )
    }

    @Test
    fun `salary bounds are single sided when left blank`() {
        val onlyMin = baseConfig(minSalary = 20)
        assertFalse(
            JobFilterEngine.shouldApply("Android", "公司", "成都", "10-15K", "", onlyMin, checkDetail = false).first
        )
        assertTrue(
            JobFilterEngine.shouldApply("Android", "公司", "成都", "15-25K", "", onlyMin, checkDetail = false).first
        )

        val onlyMax = baseConfig(maxSalary = 20)
        assertTrue(
            JobFilterEngine.shouldApply("Android", "公司", "成都", "10-18K", "", onlyMax, checkDetail = false).first
        )
        assertFalse(
            JobFilterEngine.shouldApply("Android", "公司", "成都", "25-35K", "", onlyMax, checkDetail = false).first
        )
    }
}
