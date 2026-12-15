package com.tacke.benchmark.data.repository

import android.util.Log
import com.tacke.benchmark.data.api.RetrofitClient
import com.tacke.benchmark.data.model.BenchmarkScores
import com.tacke.benchmark.data.model.MaxScoreResponse
import com.tacke.benchmark.data.model.MedianScoreResponse
import com.tacke.benchmark.data.model.ScoreType
import com.tacke.benchmark.data.model.SearchItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BenchmarkRepository {

    suspend fun searchGpu(query: String): Result<List<SearchItem>> = withContext(Dispatchers.IO) {
        try {
            Log.d("BenchmarkRepo", "searchGpu called with query: $query")
            val url = "https://www.3dmark.com/proxycon/ajax/search/gpuname?term=${java.net.URLEncoder.encode(query, "UTF-8")}"
            val request = okhttp3.Request.Builder().url(url).build()
            val response = RetrofitClient.okHttpClient.newCall(request).execute()
            val body = response.body?.string() ?: throw Exception("响应为空")
            Log.d("BenchmarkRepo", "searchGpu response: $body")
            val items = RetrofitClient.gson.fromJson(body, Array<SearchItem>::class.java)?.toList().orEmpty()
            Log.d("BenchmarkRepo", "searchGpu result size: ${items.size}")
            Result.success(items)
        } catch (e: Exception) {
            Log.e("BenchmarkRepo", "searchGpu failed", e)
            Result.failure(e)
        }
    }

    suspend fun getBenchmarkScores(
        scoreType: ScoreType,
        hardwareId: Int
    ): Result<BenchmarkScores> = withContext(Dispatchers.IO) {
        try {
            // 部分项目对该显卡没有成绩：maxValue 为 0，median 为 "NaN"。
            // 两个接口分别容错，缺失的字段保留为 null，避免 NaN 进入 UI 计算导致闪退。
            val maxScore = fetchMaxScore(scoreType, hardwareId)
            val medianScore = fetchMedianScore(scoreType, hardwareId)
            val scores = BenchmarkScores(maxScore = maxScore, medianScore = medianScore)
            if (scores.hasAnyScore) {
                Result.success(scores)
            } else {
                Result.failure(Exception("该项目暂无数据"))
            }
        } catch (e: Exception) {
            Log.e("BenchmarkRepo", "getBenchmarkScores failed", e)
            Result.failure(e)
        }
    }

    private fun fetchMaxScore(scoreType: ScoreType, hardwareId: Int): Int? {
        return try {
            val url = "https://www.3dmark.com/proxycon/ajax/newsearch?test=${scoreType.code}&gpuId=$hardwareId&gpuCount=1&scoreType=graphicsScore"
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7")
                .build()
            RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw Exception("HTTP ${response.code}")
                val body = response.body?.string()?.takeIf { it.isNotBlank() }
                    ?: throw Exception("响应为空")
                val parsed = RetrofitClient.gson.fromJson(body, MaxScoreResponse::class.java)
                parsed?.maxValue?.takeIf { it > 0 }
            }
        } catch (e: Exception) {
            Log.w("BenchmarkRepo", "fetchMaxScore failed for ${scoreType.code} gpu=$hardwareId: ${e.message}")
            null
        }
    }

    private fun fetchMedianScore(scoreType: ScoreType, hardwareId: Int): Double? {
        return try {
            val url = "https://www.3dmark.com/proxycon/ajax/medianscore?test=${scoreType.code}&gpuId=$hardwareId&gpuCount=1&country=&scoreType=graphicsScore"
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.7")
                .build()
            RetrofitClient.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw Exception("HTTP ${response.code}")
                val body = response.body?.string()?.takeIf { it.isNotBlank() }
                    ?: throw Exception("响应为空")
                val parsed = RetrofitClient.gson.fromJson(body, MedianScoreResponse::class.java)
                parsed?.median?.takeIf { it.isFinite() && it > 0.0 }
            }
        } catch (e: Exception) {
            Log.w("BenchmarkRepo", "fetchMedianScore failed for ${scoreType.code} gpu=$hardwareId: ${e.message}")
            null
        }
    }
}
