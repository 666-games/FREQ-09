package com.example.update

import com.example.BuildConfig

data class PatchNoteEntry(
    val version: String,
    val buildCode: Int,
    val date: String,
    val summary: String
)

object AppReleaseInfo {
    val versionName: String = BuildConfig.VERSION_NAME
    val versionCode: Int = BuildConfig.VERSION_CODE
    val applicationId: String = BuildConfig.APPLICATION_ID
    const val CHANNEL_LABEL: String = "GITHUB / APK"

    val PATCH_NOTES: List<PatchNoteEntry> = listOf(
        PatchNoteEntry(
            version = "1.0.6",
            buildCode = 7,
            date = "21.12.2026",
            summary = "Реалистичные вылазки на ~3 часа: дорога туда, цель и обратный путь до базы (10 этапов по 18 минут в режиме ×1, ускорение ×10 — ~18 минут) + отображение оставшегося времени рейса на карте."
        ),
        PatchNoteEntry(
            version = "1.0.5",
            buildCode = 6,
            date = "21.12.2026",
            summary = "Автоматическая сборка релизного APK в GitHub Actions без настройки ключей вручную (для работы живого ИИ на телефоне) и упрощённая вставка любой ссылки на репозиторий GitHub."
        ),
        PatchNoteEntry(
            version = "1.0.4",
            buildCode = 5,
            date = "21.12.2026",
            summary = "Отряды по 4 бойца с постоянным пульсом в 2 ряда сверху, разворачиваемые «Карта сектора» и «Эфир и истории», скрытые % шансы в приказах, удаление бойца прямо из слота отряда и понятная проверка связи с AI / GitHub."
        ),
        PatchNoteEntry(
            version = "1.0.3",
            buildCode = 4,
            date = "21.12.2026",
            summary = "Живая база: жизнь в казарме (драки, романы, слухи), регулярные расходы на содержание базы, личная летопись каждого бойца, 5 фракций Улья (влияют на цены и засады) и сводка событий, пока вас не было."
        ),
        PatchNoteEntry(
            version = "1.0.2",
            buildCode = 3,
            date = "21.12.2026",
            summary = "Добавлена короткая стартовая заставка «666 games» с красными рожками, хвостом, вилами и пропуском по нажатию."
        ),
        PatchNoteEntry(
            version = "1.0.1",
            buildCode = 2,
            date = "21.12.2026",
            summary = "Отряды по 8 слотов, вкладки Заказы/Люди, усталость и сон, портреты, смешанные черты, динамические позывные, кликабельные слоты снаряжения и бесплатные патчи через GitHub Releases."
        ),
        PatchNoteEntry(
            version = "1.0.0",
            buildCode = 1,
            date = "21.12.2026",
            summary = "Первый релиз терминала «Частота-9»: радиоэфир, автономные миссии, генератор историй, склад/магазин/цех/лаборатория и заточка."
        )
    )
}
