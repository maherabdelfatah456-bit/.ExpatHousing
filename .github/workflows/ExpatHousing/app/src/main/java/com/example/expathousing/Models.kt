package com.example.expathousing

data class User(
    val id: Long,
    val fullName: String,
    val username: String,
    val phone: String,
    val university: String,
    val avatarPath: String?
)

data class Apartment(
    val id: Long,
    val ownerId: Long,
    val title: String,
    val university: String,
    val price: Int,
    val isAvailable: Boolean,
    val hasWifi: Boolean,
    val hasAc: Boolean,
    val hasWasher: Boolean,
    val beds: Int,
    val description: String,
    val landlordPhone: String,
    val imagePaths: List<String>,
    val avgRating: Float,
    val reviewCount: Int,
    val isFavorite: Boolean = false
)

data class Review(
    val id: Long,
    val apartmentId: Long,
    val userId: Long,
    val userName: String,
    val rating: Int,
    val comment: String,
    val createdAt: Long
)
