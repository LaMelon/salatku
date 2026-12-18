package com.example.shalatku.data

import retrofit2.http.GET
import retrofit2.http.Path

interface ReminderApiService {
    @GET("todos")
    suspend fun getReminders(): List<Reminder>

    @GET("todos/{id}")
    suspend fun getReminder(@Path("id") id: Int): Reminder
}
