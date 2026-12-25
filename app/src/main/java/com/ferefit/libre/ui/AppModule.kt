package com.ferefit.libre.ui

enum class AppModule(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    Ai(
        id = "ai",
        title = "Traducción e IA",
        subtitle = "Traductor sin conexión y asistente local",
    ),
    Maps(
        id = "maps",
        title = "Mapas y navegación",
        subtitle = "Coordenadas, rumbo y envío de navegación al reloj",
    ),
    Prayer(
        id = "prayer",
        title = "Oración y Corán",
        subtitle = "Horarios de oración, qibla y suras",
    ),
    WhiteNoise(
        id = "whitenoise",
        title = "Ruido blanco",
        subtitle = "Sonidos sintetizados para dormir y concentrarse",
    ),
    WomenHealth(
        id = "women",
        title = "Salud femenina",
        subtitle = "Ciclo menstrual, predicciones y registros",
    ),
    WatchFaces(
        id = "watchfaces",
        title = "Tienda de esferas",
        subtitle = "Catálogo local de esferas y vista previa",
    ),
}
