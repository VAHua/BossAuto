package io.github.vahuaer.bosshelper.data

import io.github.vahuaer.bosshelper.data.entity.ResumeEntity

/**
 * 多份简历与岗位的智能匹配：优先匹配目标岗位关键词，其次匹配简历名称与核心技能。
 */
object ResumeMatcher {
    fun score(resume: ResumeEntity, jobTitle: String): Int {
        val title = jobTitle.trim()
        var score = if (resume.isDefault) 5 else 0
        if (title.isBlank()) return score

        val targetKeywords = ConfigRepository.splitKeywords(resume.targetJobKeywords)
        for (kw in targetKeywords) {
            if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 30
        }
        for (kw in ConfigRepository.splitKeywords(resume.name)) {
            if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 6
        }
        for (kw in ConfigRepository.splitKeywords(resume.coreSkills)) {
            if (kw.isNotBlank() && title.contains(kw, ignoreCase = true)) score += 10
        }
        return score
    }

    fun findBest(resumes: List<ResumeEntity>, jobTitle: String): ResumeEntity? {
        if (resumes.isEmpty()) return null
        return resumes.maxByOrNull { score(it, jobTitle) }
    }

    fun findBestByName(resumes: List<ResumeEntity>, jobTitle: String): ResumeEntity? =
        findBest(resumes, jobTitle)
}
