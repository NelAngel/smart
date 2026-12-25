package com.ferefit.libre.module.prayer

data class ShortSurah(
    val number: Int,
    val name: String,
    val arabicName: String,
    val verses: List<Pair<String, String>>,
)

object QuranSamples {
    val surahs: List<ShortSurah> = listOf(
        ShortSurah(
            number = 1,
            name = "Al-Fatiha",
            arabicName = "الفاتحة",
            verses = listOf(
                "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ" to "En el nombre de Alá, el Compasivo, el Misericordioso.",
                "الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ" to "Alabado sea Alá, Señor de los mundos.",
                "الرَّحْمَٰنِ الرَّحِيمِ" to "El Compasivo, el Misericordioso.",
                "مَالِكِ يَوْمِ الدِّينِ" to "Dueño del Día del Juicio.",
                "إِيَّاكَ نَعْبُدُ وَإِيَّاكَ نَسْتَعِينُ" to "Solo a Ti adoramos y solo a Ti pedimos ayuda.",
                "اهْدِنَا الصِّرَاطَ الْمُسْتَقِيمَ" to "Guíanos por el camino recto.",
                "صِرَاطَ الَّذِينَ أَنْعَمْتَ عَلَيْهِمْ غَيْرِ الْمَغْضُوبِ عَلَيْهِمْ وَلَا الضَّالِّينَ" to "El camino de quienes has agraciado, no el de los que han incurrido en Tu ira ni el de los extraviados.",
            ),
        ),
        ShortSurah(
            number = 112,
            name = "Al-Ikhlas",
            arabicName = "الإخلاص",
            verses = listOf(
                "قُلْ هُوَ اللَّهُ أَحَدٌ" to "Di: Él es Alá, el Único.",
                "اللَّهُ الصَّمَدُ" to "Alá, el Eterno, el Absoluto.",
                "لَمْ يَلِدْ وَلَمْ يُولَدْ" to "No ha engendrado ni ha sido engendrado.",
                "وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ" to "Y no hay nadie comparable a Él.",
            ),
        ),
        ShortSurah(
            number = 113,
            name = "Al-Falaq",
            arabicName = "الفلق",
            verses = listOf(
                "قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ" to "Di: Me refugio en el Señor del amanecer.",
                "مِن شَرِّ مَا خَلَقَ" to "Del mal de lo que ha creado.",
                "وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ" to "Del mal de la oscuridad cuando se extiende.",
                "وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ" to "Del mal de las que soplan sobre los nudos.",
                "وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ" to "Del mal del envidioso cuando envidia.",
            ),
        ),
        ShortSurah(
            number = 114,
            name = "An-Nas",
            arabicName = "الناس",
            verses = listOf(
                "قُلْ أَعُوذُ بِرَبِّ النَّاسِ" to "Di: Me refugio en el Señor de los hombres.",
                "مَلِكِ النَّاسِ" to "El Rey de los hombres.",
                "إِلَٰهِ النَّاسِ" to "El Dios de los hombres.",
                "مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ" to "Del mal del susurrador que se esconde.",
                "الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ" to "Que susurra en los pechos de los hombres.",
                "مِنَ الْجِنَّةِ وَالنَّاسِ" to "Sea de los genios o de los hombres.",
            ),
        ),
    )
}
