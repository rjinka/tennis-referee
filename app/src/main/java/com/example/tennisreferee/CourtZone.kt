package com.example.tennisreferee

enum class CourtZone(val id: String, val humanName: String) {
    BASELINE_NEAR("baseline_near", "Near Baseline"),
    BASELINE_FAR("baseline_far", "Far Baseline"),
    SIDELINE_LEFT("sideline_left", "Left Sideline"),
    SIDELINE_RIGHT("sideline_right", "Right Sideline"),
    SERVICE_LINE("service_line", "Service Line"),
    NET("net", "Net / Center");

    companion object {
        fun fromId(id: String): CourtZone? = values().find { it.id == id }
    }
}
