package com.programminghut.ann.offline

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log

class OfflineMapDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "navigation_osm.db"
        private const val DATABASE_VERSION = 1
        private const val TAG = "OfflineMapDatabase"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE destinations (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                address TEXT
            )
        """)

        db.execSQL("""
            CREATE TABLE nodes (
                id INTEGER PRIMARY KEY,
                latitude REAL NOT NULL,
                longitude REAL NOT NULL,
                name TEXT
            )
        """)

        db.execSQL("""
            CREATE TABLE edges (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                from_node INTEGER NOT NULL,
                to_node INTEGER NOT NULL,
                weight REAL NOT NULL,
                street_name TEXT
            )
        """)

        seedInitialData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS destinations")
        db.execSQL("DROP TABLE IF EXISTS nodes")
        db.execSQL("DROP TABLE IF EXISTS edges")
        onCreate(db)
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        val destinations = listOf(
            Triple("Vega City Mall", "Shopping Mall", Pair(12.8996, 77.6008)),
            Triple("Meenakshi Mall", "Shopping Mall", Pair(12.8850, 77.5977)),
            Triple("Electronic City", "Tech Hub", Pair(12.8399, 77.6770)),
            Triple("BTM Layout", "Neighborhood", Pair(12.9165, 77.6101)),
            Triple("Jayanagar", "Neighborhood", Pair(12.9250, 77.5938)),
            Triple("JP Nagar", "Neighborhood", Pair(12.9063, 77.5857)),
            Triple("Koramangala", "Neighborhood", Pair(12.9352, 77.6245)),
            Triple("Indiranagar", "Neighborhood", Pair(12.9784, 77.6408)),
            Triple("Majestic Bus Station", "Transit", Pair(12.9767, 77.5713)),
            Triple("Apollo Hospital Bannerghatta", "Hospital", Pair(12.8950, 77.5990)),
            Triple("Jayadeva Hospital", "Hospital", Pair(12.9180, 77.5890)),
            Triple("Jayanagar Metro Station", "Transit", Pair(12.9213, 77.5844)),
            Triple("Rashtreeya Vidyalaya Road Metro", "Transit", Pair(12.9297, 77.5753))
        )

        for ((name, cat, coord) in destinations) {
            db.execSQL("INSERT INTO destinations (name, category, latitude, longitude, address) VALUES (?, ?, ?, ?, ?)",
                arrayOf(name, cat, coord.first, coord.second, "Bengaluru, Karnataka"))
        }

        val nodes = listOf(
            Triple(1L, 12.9165, 77.6101),
            Triple(2L, 12.9100, 77.6050),
            Triple(3L, 12.9050, 77.6020),
            Triple(4L, 12.8996, 77.6008)
        )

        for ((id, lat, lng) in nodes) {
            db.execSQL("INSERT INTO nodes (id, latitude, longitude, name) VALUES (?, ?, ?, ?)", arrayOf(id, lat, lng, "Node $id"))
        }

        val edges = listOf(
            Triple(1L, 2L, "Bannerghatta Road"),
            Triple(2L, 3L, "Bannerghatta Road"),
            Triple(3L, 4L, "Vega City Access Road")
        )

        for ((from, to, street) in edges) {
            db.execSQL("INSERT INTO edges (from_node, to_node, weight, street_name) VALUES (?, ?, 1.2, ?)", arrayOf(from, to, street))
        }

        Log.d(TAG, "MAP_DATA_LOADED: Offline Bengaluru OSM destination database loaded successfully.")
    }
}
