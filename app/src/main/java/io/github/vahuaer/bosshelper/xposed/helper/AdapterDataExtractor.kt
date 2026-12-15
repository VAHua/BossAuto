package io.github.vahuaer.bosshelper.xposed.helper

import android.view.View
import de.robv.android.xposed.XposedBridge
import java.lang.reflect.Field
import java.lang.reflect.Modifier

/**
 * 从 RecyclerView 的 Adapter 数据源直接读取职位字段，避免遍历 TextView。
 *
 * BOSS 直聘不同版本字段名不同，这里通过「候选字段名 + 嵌套对象展开」做兼容，
 * 读不到时由上层回退到 UI 文本解析。
 */
object AdapterDataExtractor {

    data class RawJob(
        val position: Int,
        val jobTitle: String,
        val salary: String,
        val company: String,
        val region: String,
        val recruiterStatus: String,
        val jobId: String,
        val friendId: String,
        val securityId: String,
        val expectId: String,
        val lid: String,
        val friendSource: Int,
        val encryptJobId: String,
        val hasChat: Boolean,
        val communicateText: String,
        val bossName: String,
        val detailText: String,
        val greetingText: String,
        val experience: String = "",
        val education: String = "",
        val itemView: View?
    )

    private val JOB_TITLE_KEYS = listOf(
        "jobName", "jobTitle", "positionName", "jobTitleName", "positionTitle", "title"
    )
    private val SALARY_KEYS = listOf(
        "salaryDesc", "salary", "salaryName", "salaryReal", "salaryMonth", "salaryRange"
    )
    private val COMPANY_KEYS = listOf(
        "companyName", "brandName", "company", "comName", "brandNameSimple", "companyShortName"
    )
    private val CITY_KEYS = listOf(
        "cityName", "city", "locationName", "location", "areaName", "workCity", "cityDisplay"
    )
    private val DISTRICT_KEYS = listOf(
        "districtName", "district", "areaDistrict", "businessDistrict", "address", "workArea"
    )
    private val FRIEND_ID_KEYS = listOf("bossId", "friendId", "userId", "encryptBossId")
    private val EXPECT_ID_KEYS = listOf("expectId", "expectJobId")
    private val LID_KEYS = listOf("lid", "securityLid")
    private val SECURITY_ID_KEYS = listOf("securityId", "bossSecurityId", "encryptSecurityId")
    private val STATUS_KEYS = listOf(
        "bossActiveStatus", "bossActiveDesc", "activeStatus", "activeDesc",
        "bossActiveTime", "bossOnlineStatus", "activeTimeDesc"
    )
    private val JOB_ID_KEYS = listOf(
        "jobId", "encryptJobId", "securityId", "jobEncryptId", "encryptId", "jobSource"
    )
    private val EXPERIENCE_KEYS = listOf(
        "jobExperience", "workYears", "experience", "exp", "workExp", "jobExp", "experienceDesc", "workYear"
    )
    private val EDUCATION_KEYS = listOf(
        "jobDegree", "degree", "education", "eduLevel", "jobEducation", "edu", "educationDesc"
    )

    private val ITEM_METHODS = listOf(
        "getItems", "getData", "getList", "getDataList", "getJobList",
        "getAdapterData", "getShowItems", "getDatas"
    )
    private val ITEM_FIELDS = listOf(
        "items", "mItems", "data", "mData", "list", "mList",
        "dataList", "mDataList", "jobList", "mJobList"
    )

    private val fieldCache = HashMap<Class<*>, List<Field>>()
    private var lastLogAt = 0L

    fun extract(recyclerView: View): List<RawJob> {
        return try {
            val adapter = invokeNoArg(recyclerView, "getAdapter") ?: return emptyList()
            val items = obtainItems(adapter)
            if (items.isEmpty()) return emptyList()

            val layoutManager = invokeNoArg(recyclerView, "getLayoutManager")
            val result = ArrayList<RawJob>()

            items.forEachIndexed { index, item ->
                if (item == null) return@forEachIndexed
                val fields = flatten(item)
                val title = pickString(fields, JOB_TITLE_KEYS)
                if (title.isBlank() || title.length > 40) return@forEachIndexed

                val salary = pickString(fields, SALARY_KEYS)
                val company = pickString(fields, COMPANY_KEYS)
                val city = pickString(fields, CITY_KEYS)
                val district = pickString(fields, DISTRICT_KEYS)
                val region = when {
                    city.isBlank() -> district
                    district.isBlank() -> city
                    district.contains(city) || city.contains(district) -> city
                    else -> "$city·$district"
                }
                val status = pickString(fields, STATUS_KEYS, allowNumber = false)
                val jobId = pickString(fields, JOB_ID_KEYS)
                val friendId = pickString(fields, FRIEND_ID_KEYS)
                val securityId = pickString(fields, SECURITY_ID_KEYS)
                val expectId = pickString(fields, EXPECT_ID_KEYS)
                val lid = pickString(fields, LID_KEYS)
                val friendSource = (fields["friendSource"] as? Number)?.toInt() ?: 0
                val encryptJobId = pickString(fields, listOf("encryptJobId"))
                val hasChat = (fields["hasChat"] as? Boolean) ?: false
                val communicateText = pickString(fields, listOf("communicateText"))
                val bossName = pickString(fields, listOf("bossName"))
                val detailText = pickString(
                    fields,
                    listOf("postDescription", "jobPreviewDesc", "jobDescription", "jobDescText")
                )
                // ServerJobCardBean.greeting 是 ServerGreeBean，content 为招呼语内容
                val greetingText = objectStringField(fields["greeting"], "content")
                val experience = pickString(fields, EXPERIENCE_KEYS, allowNumber = false)
                val education = pickString(fields, EDUCATION_KEYS, allowNumber = false)

                result.add(
                    RawJob(
                        position = index,
                        jobTitle = title,
                        salary = salary,
                        company = company,
                        region = region,
                        recruiterStatus = status,
                        jobId = jobId,
                        friendId = friendId,
                        securityId = securityId,
                        expectId = expectId,
                        lid = lid,
                        friendSource = friendSource,
                        encryptJobId = encryptJobId,
                        hasChat = hasChat,
                        communicateText = communicateText,
                        bossName = bossName,
                        detailText = detailText,
                        greetingText = greetingText,
                        experience = experience,
                        education = education,
                        itemView = findViewByPosition(recyclerView, layoutManager, index)
                    )
                )
            }

            val now = System.currentTimeMillis()
            if (result.isNotEmpty() && now - lastLogAt > 15_000L) {
                lastLogAt = now
                val first = result.first()
                XposedBridge.log(
                    "BOSS Auto [Fast] adapter=${adapter.javaClass.name} items=${items.size} " +
                        "first=[${first.jobTitle}|${first.company}|${first.salary}|${first.region}|${first.recruiterStatus}]"
                )
            }
            result
        } catch (t: Throwable) {
            XposedBridge.log("BOSS Auto [Fast] extract failed: ${t.message}")
            emptyList()
        }
    }

    private fun obtainItems(adapter: Any): List<Any?> {
        for (name in ITEM_METHODS) {
            val value = invokeNoArg(adapter, name)
            if (value is List<*>) return value
        }
        for (name in ITEM_FIELDS) {
            val value = getFieldDeep(adapter, name)
            if (value is List<*>) return value
        }
        // 回退：getItemCount + getItem(index)
        val count = (invokeNoArg(adapter, "getItemCount") as? Int) ?: 0
        if (count in 1..200) {
            val list = ArrayList<Any?>(count)
            for (i in 0 until count) {
                list.add(invokeOneArg(adapter, "getItem", i))
            }
            return list
        }
        return emptyList()
    }

    private fun findViewByPosition(recyclerView: View, layoutManager: Any?, position: Int): View? {
        if (layoutManager != null) {
            try {
                val method = layoutManager.javaClass.methods.firstOrNull {
                    it.name == "findViewByPosition" &&
                        it.parameterTypes.size == 1 &&
                        it.parameterTypes[0] == Int::class.javaPrimitiveType
                }
                val value = method?.invoke(layoutManager, position)
                if (value is View) return value
            } catch (t: Throwable) {
                // ignore
            }
        }
        return null
    }

    private fun invokeNoArg(target: Any, name: String): Any? {
        try {
            var clazz: Class<*>? = target.javaClass
            while (clazz != null) {
                val method = clazz.declaredMethods.firstOrNull {
                    it.name == name && it.parameterTypes.isEmpty()
                }
                if (method != null) {
                    method.isAccessible = true
                    return method.invoke(target)
                }
                clazz = clazz.superclass
            }
        } catch (t: Throwable) {
            // ignore
        }
        return null
    }

    private fun invokeOneArg(target: Any, name: String, arg: Int): Any? {
        try {
            var clazz: Class<*>? = target.javaClass
            while (clazz != null) {
                val method = clazz.declaredMethods.firstOrNull {
                    it.name == name &&
                        it.parameterTypes.size == 1 &&
                        it.parameterTypes[0] == Int::class.javaPrimitiveType
                }
                if (method != null) {
                    method.isAccessible = true
                    return method.invoke(target, arg)
                }
                clazz = clazz.superclass
            }
        } catch (t: Throwable) {
            // ignore
        }
        return null
    }

    private fun getFieldDeep(target: Any, name: String): Any? {
        try {
            var clazz: Class<*>? = target.javaClass
            while (clazz != null) {
                val field = clazz.declaredFields.firstOrNull { it.name == name }
                if (field != null) {
                    field.isAccessible = true
                    return field.get(target)
                }
                clazz = clazz.superclass
            }
        } catch (t: Throwable) {
            // ignore
        }
        return null
    }

    private fun fieldsOf(clazz: Class<*>): List<Field> {
        return fieldCache.getOrPut(clazz) {
            val list = ArrayList<Field>()
            var current: Class<*>? = clazz
            while (current != null && current != Any::class.java) {
                for (field in current.declaredFields) {
                    if (Modifier.isStatic(field.modifiers)) continue
                    try {
                        field.isAccessible = true
                    } catch (t: Throwable) {
                        // ignore
                    }
                    list.add(field)
                }
                current = current.superclass
            }
            list
        }
    }

    private fun flatten(obj: Any, depth: Int = 0, out: MutableMap<String, Any?> = HashMap()): Map<String, Any?> {
        if (depth > 2) return out
        for (field in fieldsOf(obj.javaClass)) {
            val value = try {
                field.get(obj)
            } catch (t: Throwable) {
                null
            }
            out[field.name] = value
            if (value != null && shouldDescend(value)) {
                flatten(value, depth + 1, out)
            }
        }
        return out
    }

    private fun shouldDescend(value: Any): Boolean {
        if (value is String || value is Number || value is Boolean || value is Char) return false
        if (value is Collection<*> || value is Map<*, *>) return false
        return value.javaClass.name.startsWith("com.hpbr")
    }

    private fun objectStringField(obj: Any?, fieldName: String): String {
        if (obj == null) return ""
        return try {
            val field = obj.javaClass.getField(fieldName)
            (field.get(obj) as? String)?.trim() ?: ""
        } catch (t: Throwable) {
            ""
        }
    }

    private fun pickString(
        fields: Map<String, Any?>,
        keys: List<String>,
        allowNumber: Boolean = true
    ): String {
        for (key in keys) {
            val value = fields[key] ?: continue
            val raw = when (value) {
                is String -> value
                is Number -> if (allowNumber) value.toString() else ""
                else -> ""
            }
            val text = raw.trim()
            if (text.isNotEmpty() && !text.equals("null", ignoreCase = true)) {
                return text
            }
        }
        return ""
    }
}
