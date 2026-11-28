package com.example.util

import androidx.compose.ui.graphics.Color

enum class GalleryCategory { AVATAR, BANNER, TEAM_EMBLEM }

data class OfficialGalleryAsset(
    val id: String,
    val label: String,
    val category: GalleryCategory,
    val primaryColor: Color,
    val secondaryColor: Color,
    val symbolTag: String
)

object ArenaGalleryAssets {
    val officialAvatars = listOf(
        OfficialGalleryAsset("avatar_cyber_1", "Neon Striker", GalleryCategory.AVATAR, Color(0xFF00E5FF), Color(0xFF0A2E47), "NS"),
        OfficialGalleryAsset("avatar_cyber_2", "Crimson Phantom", GalleryCategory.AVATAR, Color(0xFFFF3366), Color(0xFF3E0B22), "CP"),
        OfficialGalleryAsset("avatar_cyber_3", "Apex Gold", GalleryCategory.AVATAR, Color(0xFFFFB800), Color(0xFF3A2800), "AG"),
        OfficialGalleryAsset("avatar_cyber_4", "Volt Tactician", GalleryCategory.AVATAR, Color(0xFF00E676), Color(0xFF053821), "VT"),
        OfficialGalleryAsset("avatar_cyber_5", "Indigo Titan", GalleryCategory.AVATAR, Color(0xFF7C4DFF), Color(0xFF21104C), "IT"),
        OfficialGalleryAsset("avatar_cyber_6", "Solar Vanguard", GalleryCategory.AVATAR, Color(0xFFFF6D00), Color(0xFF3D1A00), "SV")
    )

    val officialBanners = listOf(
        OfficialGalleryAsset("banner_esports_1", "Cyber Arena", GalleryCategory.BANNER, Color(0xFF00E5FF), Color(0xFF141E38), "ARENA"),
        OfficialGalleryAsset("banner_esports_2", "Crimson Clash", GalleryCategory.BANNER, Color(0xFFFF3366), Color(0xFF230E24), "CLASH"),
        OfficialGalleryAsset("banner_esports_3", "Championship Gold", GalleryCategory.BANNER, Color(0xFFFFB800), Color(0xFF241B08), "CHAMP"),
        OfficialGalleryAsset("banner_esports_4", "Emerald Circuit", GalleryCategory.BANNER, Color(0xFF00E676), Color(0xFF0B291E), "CIRCUIT"),
        OfficialGalleryAsset("banner_esports_5", "Hyper Violet", GalleryCategory.BANNER, Color(0xFF7C4DFF), Color(0xFF1A1138), "HYPER"),
        OfficialGalleryAsset("banner_esports_6", "Inferno Grid", GalleryCategory.BANNER, Color(0xFFFF5722), Color(0xFF2D120A), "GRID")
    )

    val officialTeamEmblems = listOf(
        OfficialGalleryAsset("team_emblem_1", "Volt Crest", GalleryCategory.TEAM_EMBLEM, Color(0xFF00E5FF), Color(0xFF0E233A), "VLT"),
        OfficialGalleryAsset("team_emblem_2", "Crimson Fang", GalleryCategory.TEAM_EMBLEM, Color(0xFFFF3366), Color(0xFF360B1E), "FNG"),
        OfficialGalleryAsset("team_emblem_3", "Crown Legion", GalleryCategory.TEAM_EMBLEM, Color(0xFFFFB800), Color(0xFF332200), "CRN"),
        OfficialGalleryAsset("team_emblem_4", "Venom Squad", GalleryCategory.TEAM_EMBLEM, Color(0xFF00E676), Color(0xFF072E1B), "VNM")
    )

    val allAssets = officialAvatars + officialBanners + officialTeamEmblems

    fun resolve(key: String?): OfficialGalleryAsset =
        allAssets.firstOrNull { it.id == key } ?: officialBanners.first()

    fun resolveAvatar(key: String?): OfficialGalleryAsset =
        officialAvatars.firstOrNull { it.id == key } ?: officialAvatars.first()

    fun resolveTeamEmblem(key: String?): OfficialGalleryAsset =
        officialTeamEmblems.firstOrNull { it.id == key } ?: officialTeamEmblems.first()
}
