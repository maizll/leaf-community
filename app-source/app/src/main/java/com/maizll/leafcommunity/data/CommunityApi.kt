package com.maizll.leafcommunity.data

/**
 * 业务接口封装：阶段 0 只做首页列表与详情两个读接口（均为 nopriv）。
 */
object CommunityApi {

    /** 首页列表：type = post（动态）/ shop（商城），tax 为空表示全部 */
    suspend fun getList(
        page: Int,
        type: String = "post",
        tax: String = "",
        perPage: Int = 10,
        sort: String = "",
    ): ApiEnvelope {
        val params = LinkedHashMap<String, String>()
        params["page"] = page.toString()
        params["per_page"] = perPage.toString()
        params["type"] = type
        params["tax"] = tax
        if (sort.isNotBlank()) params["sort"] = sort
        return ApiClient.post("mobile_community_get_list", params)
    }

    /** 帖子详情：阶段 0 只验证能拿到 content，渲染留给阶段 1 */
    suspend fun getPost(id: Long): PostDetail {
        val env = ApiClient.post("mobile_community_get_post", mapOf("id" to id.toString()))
        val obj = env.data.firstOrNull() ?: throw ApiException("详情为空")
        return PostDetail(id = id, raw = obj)
    }
}
