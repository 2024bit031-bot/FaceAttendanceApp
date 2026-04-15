package com.example.faceattendanceapp

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    @Multipart
    @POST("recognize")
    suspend fun uploadImage(
        @Part image: MultipartBody.Part
    ): Response<ResponseBody>

    @Multipart
    @POST("register")
    suspend fun registerUser(
        @Part image: MultipartBody.Part,
        @Part("name") name: String,
        @Part("roll") roll: String
    ): Response<ResponseBody>
}
