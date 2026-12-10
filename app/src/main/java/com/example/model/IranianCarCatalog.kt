package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class CarManufacturer(val titleFa: String, val subtitleEn: String) {
    IKCO("ایران خودرو", "IKCO"),
    SAIPA("سایپا", "SAIPA"),
    PARS_KHODRO("پارس خودرو", "Pars Khodro"),
    MVM("مدیران خودرو", "MVM / Fownix"),
    BAHMAN("بهمن موتور", "Bahman Motor"),
    KERMAN("کرمان موتور", "Kerman Motor")
}

enum class CarBodyStyle(val titleFa: String) {
    CLASSIC_SEDAN("سدان کلاسیک"),
    SPORT_SEDAN("سدان مدرن"),
    HATCHBACK("هاچ‌بک"),
    CROSSOVER_SUV("کراس‌اوور / شاسی‌بلند")
}

enum class HeadlightStyle {
    RECTANGULAR_CLASSIC,
    ANGLED_SPORT,
    SHARP_LED_DRL,
    SUV_SPLIT_LED
}

enum class GrilleStyle {
    HORIZONTAL_SLATS,
    PEUGEOT_MESH,
    CHROME_BAR_WIDE,
    DIAMOND_SUV
}

enum class CarPaintColor(
    val id: String,
    val titleFa: String,
    val primary: Color,
    val highlight: Color,
    val shadow: Color
) {
    SILVER("silver", "نقره‌ای متالیک", Color(0xFF9AA5B4), Color(0xFFE2E8F0), Color(0xFF475569)),
    WHITE("white", "سفید صدفی", Color(0xFFDCE3EC), Color(0xFFFFFFFF), Color(0xFF7B8798)),
    GRAPHITE("graphite", "نوک‌مدادی", Color(0xFF525E6E), Color(0xFF8C99AA), Color(0xFF232B36)),
    BLACK("black", "مشکی متالیک", Color(0xFF1F2733), Color(0xFF4A5568), Color(0xFF0A0E14)),
    NAVY("navy", "آبی کبود", Color(0xFF233B66), Color(0xFF4E73B5), Color(0xFF0E1B33)),
    CRIMSON("crimson", "قرمز آلبالویی", Color(0xFF7F1D2D), Color(0xFFC83E53), Color(0xFF3A0A13));

    companion object {
        fun fromId(id: String): CarPaintColor = entries.firstOrNull { it.id == id } ?: SILVER
    }
}

data class IranianCarModel(
    val id: String,
    val nameFa: String,
    val subtitleEn: String,
    val manufacturer: CarManufacturer,
    val bodyStyle: CarBodyStyle,
    val headlightStyle: HeadlightStyle,
    val grilleStyle: GrilleStyle,
    @DrawableRes val drawableRes: Int,
    val rimLabelFa: String = "رینگ فابریک کارخانه",
    val usesPhotoreal405Asset: Boolean = false
)

object IranianCarCatalog {

    val allModels: List<IranianCarModel> = listOf(
        // ایران خودرو (IKCO)
        IranianCarModel(
            id = "ikco_peugeot_405",
            nameFa = "پژو ۴۰۵",
            subtitleEn = "Peugeot 405 GLX / SLX",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.RECTANGULAR_CLASSIC,
            grilleStyle = GrilleStyle.HORIZONTAL_SLATS,
            drawableRes = R.drawable.img_car_closed,
            rimLabelFa = "رینگ اسپرت خرچنگی",
            usesPhotoreal405Asset = true
        ),
        IranianCarModel(
            id = "ikco_peugeot_pars",
            nameFa = "پژو پارس",
            subtitleEn = "Peugeot Pars ELX / TU5",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_pars
        ),
        IranianCarModel(
            id = "ikco_peugeot_206",
            nameFa = "پژو ۲۰۶",
            subtitleEn = "Peugeot 206 Hatchback",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.HATCHBACK,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_206
        ),
        IranianCarModel(
            id = "ikco_peugeot_206_sd",
            nameFa = "پژو ۲۰۶ اس‌دی",
            subtitleEn = "Peugeot 206 SD",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_206_sd
        ),
        IranianCarModel(
            id = "ikco_peugeot_207",
            nameFa = "پژو ۲۰۷",
            subtitleEn = "Peugeot 207i",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.HATCHBACK,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_207
        ),
        IranianCarModel(
            id = "ikco_samand_soren",
            nameFa = "سمند / سورن پلاس",
            subtitleEn = "Samand / Soren Plus",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_ikco_soren
        ),
        IranianCarModel(
            id = "ikco_dena_plus",
            nameFa = "دنا پلاس",
            subtitleEn = "Dena Plus Turbo",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_ikco_dena_plus
        ),
        IranianCarModel(
            id = "ikco_tara",
            nameFa = "تارا",
            subtitleEn = "Tara V1 / V4",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_tara
        ),
        IranianCarModel(
            id = "ikco_runna_plus",
            nameFa = "رانا پلاس",
            subtitleEn = "Runna Plus",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.PEUGEOT_MESH,
            drawableRes = R.drawable.img_car_ikco_runna
        ),
        IranianCarModel(
            id = "ikco_reera",
            nameFa = "ری‌را",
            subtitleEn = "IKCO Reera Crossover",
            manufacturer = CarManufacturer.IKCO,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_ikco_reera
        ),

        // سایپا (SAIPA)
        IranianCarModel(
            id = "saipa_pride_131",
            nameFa = "پراید ۱۳۱ / ۱۳۲",
            subtitleEn = "Pride 131 / 132",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.RECTANGULAR_CLASSIC,
            grilleStyle = GrilleStyle.HORIZONTAL_SLATS,
            drawableRes = R.drawable.img_car_saipa_pride_131
        ),
        IranianCarModel(
            id = "saipa_pride_111",
            nameFa = "پراید ۱۱۱",
            subtitleEn = "Pride 111 Hatchback",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.HATCHBACK,
            headlightStyle = HeadlightStyle.RECTANGULAR_CLASSIC,
            grilleStyle = GrilleStyle.HORIZONTAL_SLATS,
            drawableRes = R.drawable.img_car_saipa_pride_111
        ),
        IranianCarModel(
            id = "saipa_tiba",
            nameFa = "تیبا / تیبا ۲",
            subtitleEn = "Tiba / Tiba 2",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.HORIZONTAL_SLATS,
            drawableRes = R.drawable.img_car_saipa_tiba
        ),
        IranianCarModel(
            id = "saipa_saina",
            nameFa = "ساینا اس",
            subtitleEn = "Saina S",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_saipa_saina
        ),
        IranianCarModel(
            id = "saipa_quick",
            nameFa = "کوییک",
            subtitleEn = "Quick R / S / GX",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.HATCHBACK,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_saipa_quick
        ),
        IranianCarModel(
            id = "saipa_shahin",
            nameFa = "شاهین",
            subtitleEn = "Shahin G / Plus",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_saipa_shahin
        ),
        IranianCarModel(
            id = "saipa_atlas",
            nameFa = "اطلس",
            subtitleEn = "Atlas",
            manufacturer = CarManufacturer.SAIPA,
            bodyStyle = CarBodyStyle.HATCHBACK,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_saipa_atlas
        ),

        // پارس خودرو (Pars Khodro)
        IranianCarModel(
            id = "pars_tondar_90",
            nameFa = "تندر ۹۰ (ال ۹۰)",
            subtitleEn = "Tondar 90 / L90",
            manufacturer = CarManufacturer.PARS_KHODRO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.RECTANGULAR_CLASSIC,
            grilleStyle = GrilleStyle.HORIZONTAL_SLATS,
            drawableRes = R.drawable.img_car_pars_l90
        ),
        IranianCarModel(
            id = "pars_sahand",
            nameFa = "سهند",
            subtitleEn = "Sahand S / G",
            manufacturer = CarManufacturer.PARS_KHODRO,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_pars_sahand
        ),
        IranianCarModel(
            id = "pars_cadilla_p90",
            nameFa = "پارس نوآ (P90)",
            subtitleEn = "Pars Nova P90",
            manufacturer = CarManufacturer.PARS_KHODRO,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_pars_p90
        ),

        // مدیران خودرو (MVM / Fownix)
        IranianCarModel(
            id = "mvm_x22_pro",
            nameFa = "ام‌وی‌ام X22 پرو",
            subtitleEn = "MVM X22 Pro",
            manufacturer = CarManufacturer.MVM,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_mvm_x22
        ),
        IranianCarModel(
            id = "mvm_x55_pro",
            nameFa = "ام‌وی‌ام X55 پرو",
            subtitleEn = "MVM X55 Pro",
            manufacturer = CarManufacturer.MVM,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_mvm_x55
        ),
        IranianCarModel(
            id = "mvm_arrizo_6",
            nameFa = "آریزو ۶ پرو",
            subtitleEn = "Fownix Arrizo 6 Pro",
            manufacturer = CarManufacturer.MVM,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_mvm_arrizo6
        ),
        IranianCarModel(
            id = "mvm_tiggo_7_pro",
            nameFa = "تیگو ۷ / ۸ پرو",
            subtitleEn = "Fownix Tiggo 7 / 8 Pro",
            manufacturer = CarManufacturer.MVM,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_mvm_tiggo7
        ),

        // بهمن موتور (Bahman Motor)
        IranianCarModel(
            id = "bahman_fidelity",
            nameFa = "فیدلیتی",
            subtitleEn = "Fidelity Prime / Prestige",
            manufacturer = CarManufacturer.BAHMAN,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_bahman_fidelity
        ),
        IranianCarModel(
            id = "bahman_dignity",
            nameFa = "دیگنیتی",
            subtitleEn = "Dignity Prime / Prestige",
            manufacturer = CarManufacturer.BAHMAN,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_bahman_dignity
        ),
        IranianCarModel(
            id = "bahman_respect",
            nameFa = "ریسپکت",
            subtitleEn = "Respect Prime",
            manufacturer = CarManufacturer.BAHMAN,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_bahman_respect
        ),

        // کرمان موتور (Kerman Motor)
        IranianCarModel(
            id = "kerman_jac_s5",
            nameFa = "جک S5",
            subtitleEn = "JAC S5 / New Face",
            manufacturer = CarManufacturer.KERMAN,
            bodyStyle = CarBodyStyle.CROSSOVER_SUV,
            headlightStyle = HeadlightStyle.SUV_SPLIT_LED,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_kerman_jac_s5
        ),
        IranianCarModel(
            id = "kerman_kmc_j7",
            nameFa = "کی‌ام‌سی J7",
            subtitleEn = "KMC J7",
            manufacturer = CarManufacturer.KERMAN,
            bodyStyle = CarBodyStyle.SPORT_SEDAN,
            headlightStyle = HeadlightStyle.SHARP_LED_DRL,
            grilleStyle = GrilleStyle.DIAMOND_SUV,
            drawableRes = R.drawable.img_car_kerman_kmc_j7
        ),
        IranianCarModel(
            id = "kerman_jac_j4",
            nameFa = "جک J4",
            subtitleEn = "JAC J4",
            manufacturer = CarManufacturer.KERMAN,
            bodyStyle = CarBodyStyle.CLASSIC_SEDAN,
            headlightStyle = HeadlightStyle.ANGLED_SPORT,
            grilleStyle = GrilleStyle.CHROME_BAR_WIDE,
            drawableRes = R.drawable.img_car_kerman_jac_j4
        )
    )

    fun findById(id: String): IranianCarModel =
        allModels.firstOrNull { it.id == id } ?: allModels.first()

    fun byManufacturer(manufacturer: CarManufacturer): List<IranianCarModel> =
        allModels.filter { it.manufacturer == manufacturer }
}
