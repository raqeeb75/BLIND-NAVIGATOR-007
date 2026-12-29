package com.programminghut.ann.offline

import android.content.Context

data class Destination(
    val id: Long,
    val name: String,
    val category: String,
    val latitude: Double,
    val longitude: Double,
    val address: String?
)

class DestinationSearch(context: Context) {

    private val dbHelper = OfflineMapDatabase(context)

    fun searchDestinations(query: String): List<Destination> {
        val results = mutableListOf<Destination>()
        val db = dbHelper.readableDatabase
        val q = "%${query.trim()}%"
        val cursor = db.rawQuery(
            "SELECT id, name, category, latitude, longitude, address FROM destinations WHERE name LIKE ? OR category LIKE ? ORDER BY name ASC LIMIT 10",
            arrayOf(q, q)
        )

        cursor.use {
            while (it.moveToNext()) {
                results.add(
                    Destination(
                        id = it.getLong(0),
                        name = it.getString(1),
                        category = it.getString(2),
                        latitude = it.getDouble(3),
                        longitude = it.getDouble(4),
                        address = it.getString(5)
                    )
                )
            }
        }
        return results
    }

    fun findNearestByCategory(categoryQuery: String): Destination? {
        val db = dbHelper.readableDatabase
        val q = "%${categoryQuery.trim()}%"
        val cursor = db.rawQuery(
            "SELECT id, name, category, latitude, longitude, address FROM destinations WHERE category LIKE ? LIMIT 1",
            arrayOf(q)
        )
        cursor.use {
            if (it.moveToFirst()) {
                return Destination(
                    id = it.getLong(0),
                    name = it.getString(1),
                    category = it.getString(2),
                    latitude = it.getDouble(3),
                    longitude = it.getDouble(4),
                    address = it.getString(5)
                )
            }
        }
        return null
    }
}
