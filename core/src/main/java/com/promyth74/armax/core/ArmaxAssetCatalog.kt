package com.promyth74.armax.core

/**
 * Built-in catalog pointing to verified extracted assets inside app/src/main/assets/.
 * Kenney Blaster Kit serves as the core backbone for "Build Your Blaster".
 */
object ArmaxAssetCatalog {

    val kenneyBlasters: List<WeaponModelAsset> = listOf(
        WeaponModelAsset(
            id = "kb_a",
            displayName = "Blaster A — Striker",
            pack = "kenney_blasters",
            category = "BLASTER",
            modelAssetPath = "models/clean_glb/kenney_blastera.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterA.png",
            sfxFireAsset = "audio/default_sfx/weapons/blaster_pistol.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/blaster_reload.ogg",
            baseDamage = 22,
            fireRateRpm = 380,
            magazineSize = 18,
            reloadMs = 1400L,
            rarity = SkinRarity.STANDARD,
        ),
        WeaponModelAsset(
            id = "kb_b",
            displayName = "Blaster B — Carbine",
            pack = "kenney_blasters",
            category = "BLASTER",
            modelAssetPath = "models/clean_glb/kenney_blasterb.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterB.png",
            sfxFireAsset = "audio/default_sfx/weapons/blaster_rifle_scifi.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/blaster_reload.ogg",
            baseDamage = 26,
            fireRateRpm = 540,
            magazineSize = 24,
            reloadMs = 1750L,
            rarity = SkinRarity.RARE,
        ),
        WeaponModelAsset(
            id = "kb_c",
            displayName = "Blaster C — Pulse SMG",
            pack = "kenney_blasters",
            category = "BLASTER",
            modelAssetPath = "models/clean_glb/kenney_blasterc.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterC.png",
            sfxFireAsset = "audio/default_sfx/weapons/laser_rapid.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/power_cell_insert.ogg",
            baseDamage = 19,
            fireRateRpm = 720,
            magazineSize = 32,
            reloadMs = 1600L,
            rarity = SkinRarity.RARE,
        ),
        WeaponModelAsset(
            id = "kb_d",
            displayName = "Blaster D — Vanguard",
            pack = "kenney_blasters",
            category = "BLASTER",
            modelAssetPath = "models/clean_glb/kenney_blasterd.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterD.png",
            sfxFireAsset = "audio/default_sfx/weapons/blaster_burst.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/blaster_reload.ogg",
            baseDamage = 32,
            fireRateRpm = 420,
            magazineSize = 20,
            reloadMs = 1950L,
            rarity = SkinRarity.EPIC,
        ),
        WeaponModelAsset(
            id = "kb_g",
            displayName = "Blaster G — Longshot",
            pack = "kenney_blasters",
            category = "SNIPER",
            modelAssetPath = "models/clean_glb/kenney_blasterg.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterG.png",
            sfxFireAsset = "audio/default_sfx/weapons/laser_sniper.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/blaster_charge_up.ogg",
            baseDamage = 68,
            fireRateRpm = 90,
            magazineSize = 8,
            reloadMs = 2400L,
            rarity = SkinRarity.LEGENDARY,
        ),
        WeaponModelAsset(
            id = "kb_n",
            displayName = "Blaster N — Apex Core",
            pack = "kenney_blasters",
            category = "BLASTER",
            modelAssetPath = "models/clean_glb/kenney_blastern.glb",
            previewAssetPath = "models/kenney_blasters/Side/blasterN.png",
            sfxFireAsset = "audio/default_sfx/weapons/railgun_shot.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/blaster_overheat_vent.ogg",
            baseDamage = 30,
            fireRateRpm = 600,
            magazineSize = 30,
            reloadMs = 1650L,
            rarity = SkinRarity.MYTHIC,
        ),
    )

    val realisticWeapons: List<WeaponModelAsset> = listOf(
        WeaponModelAsset(
            id = "ar_m416",
            displayName = "M416",
            pack = "ultimate_glb",
            category = "AR",
            modelAssetPath = "models/clean_glb/assault_rifle.glb",
            sfxFireAsset = "audio/default_sfx/weapons/ar_556_single.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/ar_reload.ogg",
            baseDamage = 28,
            fireRateRpm = 660,
            magazineSize = 30,
            rarity = SkinRarity.EPIC,
        ),
        WeaponModelAsset(
            id = "fe_ak",
            displayName = "East Assault Rifle",
            pack = "flat_east",
            category = "AR",
            modelAssetPath = "models/clean_glb/rifle_assault_east.glb",
            sfxFireAsset = "audio/default_sfx/weapons/ar_762_single.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/ar_reload.ogg",
            baseDamage = 29,
            fireRateRpm = 560,
            magazineSize = 30,
            rarity = SkinRarity.RARE,
        ),
        WeaponModelAsset(
            id = "ug_bullpup",
            displayName = "Bullpup MK-II",
            pack = "ultimate_glb",
            category = "AR",
            modelAssetPath = "models/clean_glb/bullpup.glb",
            sfxFireAsset = "audio/default_sfx/weapons/ar_556_single.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/ar_reload.ogg",
            baseDamage = 25,
            fireRateRpm = 640,
            magazineSize = 30,
            rarity = SkinRarity.EPIC,
        ),
        WeaponModelAsset(
            id = "fe_sniper",
            displayName = "East Sniper Rifle",
            pack = "flat_east",
            category = "SNIPER",
            modelAssetPath = "models/clean_glb/sniper_rifle_east.glb",
            sfxFireAsset = "audio/default_sfx/weapons/sniper_spr208.mp3",
            sfxReloadAsset = "audio/default_sfx/mechanics/sniper_reload.ogg",
            baseDamage = 78,
            fireRateRpm = 65,
            magazineSize = 6,
            reloadMs = 2600L,
            rarity = SkinRarity.LEGENDARY,
        ),
        WeaponModelAsset(
            id = "ug_shotgun",
            displayName = "Tactical Shotgun",
            pack = "ultimate_glb",
            category = "SHOTGUN",
            modelAssetPath = "models/clean_glb/shotgun.glb",
            sfxFireAsset = "audio/default_sfx/weapons/shotgun_shot.ogg",
            sfxReloadAsset = "audio/default_sfx/mechanics/shotgun_pump.ogg",
            baseDamage = 64,
            fireRateRpm = 85,
            magazineSize = 6,
            reloadMs = 2200L,
            rarity = SkinRarity.EPIC,
        ),
    )

    val allWeapons: List<WeaponModelAsset> = realisticWeapons + kenneyBlasters

    val defaultAttachments: List<BlasterAttachment> = listOf(
        BlasterAttachment("opt_holo", "1x Holo Sight", AttachmentSlot.OPTIC, null, 1.0f, 0, 0.95f),
        BlasterAttachment(
            "opt_2x",
            "2x Tactical Scope",
            AttachmentSlot.OPTIC,
            "models/clean_glb/scope.glb",
            2.0f,
            2,
            0.9f,
        ),
        BlasterAttachment(
            "opt_4x",
            "4x Marksman Scope",
            AttachmentSlot.OPTIC,
            "models/clean_glb/scope.glb",
            4.0f,
            4,
            0.85f,
        ),
        BlasterAttachment(
            "opt_6x",
            "6x Recon Scope",
            AttachmentSlot.OPTIC,
            "models/clean_glb/scope.glb",
            6.0f,
            6,
            0.82f,
        ),
        BlasterAttachment(
            "opt_8x",
            "8x Longshot Scope",
            AttachmentSlot.OPTIC,
            "models/clean_glb/scope.glb",
            8.0f,
            8,
            0.8f,
        ),
        BlasterAttachment(
            "bar_sil",
            "Silencer",
            AttachmentSlot.BARREL,
            "models/clean_glb/kenney_foambulletb.glb",
            1.0f,
            0,
            0.88f,
        ),
        BlasterAttachment(
            "grp_tac",
            "Foregrip",
            AttachmentSlot.GRIP,
            "models/clean_glb/bipod.glb",
            1.0f,
            0,
            0.82f,
        ),
        BlasterAttachment(
            "mag_ext",
            "Extended Cell",
            AttachmentSlot.MAGAZINE,
            "models/clean_glb/kenney_clipa.glb",
            1.0f,
            0,
            1.0f,
            magazineBonus = 10,
        ),
    )
}

/**
 * Categorized SoundPool/MediaPlayer asset paths matching app/src/main/assets/audio/default_sfx/.
 */
object ArmaxAudioCatalog {
    // Combat Feedback
    const val HIT_MARKER = "audio/default_sfx/combat_feedback/hit_marker_01.ogg"
    const val HEADSHOT = "audio/default_sfx/combat_feedback/headshot_01.ogg"
    const val KILL_CONFIRM = "audio/default_sfx/combat_feedback/kill_confirm_01.ogg"
    const val ARMOR_BREAK = "audio/default_sfx/combat_feedback/armor_break.ogg"
    const val HIT_STUN_ZAP = "audio/default_sfx/combat_feedback/hit_stun_zap.ogg"
    const val LOW_AMMO = "audio/default_sfx/combat_feedback/low_ammo_beep.ogg"
    const val PLAYER_WARNING = "audio/default_sfx/combat_feedback/player_warning.ogg"

    // Mechanics
    const val DRY_FIRE = "audio/default_sfx/mechanics/dry_fire.ogg"
    const val BLASTER_DRY_FIRE = "audio/default_sfx/mechanics/blaster_dry_fire.ogg"
    const val SCOPE_ADS = "audio/default_sfx/mechanics/scope_ads.ogg"
    const val WEAPON_RAISE = "audio/default_sfx/mechanics/weapon_raise.ogg"
    const val MODE_SWITCH = "audio/default_sfx/mechanics/mode_switch.ogg"

    // Tactical Items
    const val MEDKIT_ARMOR_UP = "audio/default_sfx/tactical_items/medkit_armor_up.ogg"
    const val AMMO_PICKUP = "audio/default_sfx/tactical_items/ammo_pickup.ogg"
    const val EXPLOSION_NEAR = "audio/default_sfx/tactical_items/explosion_near.ogg"
    const val EXPLOSION_HUGE = "audio/default_sfx/tactical_items/explosion_huge.ogg"
    const val GRENADE_THROW = "audio/default_sfx/tactical_items/grenade_throw.ogg"
    const val QR_SCAN_BEEP = "audio/default_sfx/tactical_items/qr_scan_beep.ogg"

    // PvE Enemies
    const val DRONE_LASER_FIRE = "audio/default_sfx/pve_enemies/drone_laser_fire.ogg"
    const val DRONE_DEATH = "audio/default_sfx/pve_enemies/drone_death_01.ogg"
    const val DRONE_SHORT_CIRCUIT = "audio/default_sfx/pve_enemies/drone_short_circuit.ogg"
    const val ZOMBIE_GROWL = "audio/default_sfx/pve_enemies/zombie_monster_growl.ogg"
    const val ZOMBIE_HIT = "audio/default_sfx/pve_enemies/zombie_monster_hit.ogg"

    // UI & BGM
    const val UI_CLICK = "audio/default_sfx/ui_and_bgm/ui_click.ogg"
    const val UI_TAB_SWITCH = "audio/default_sfx/ui_and_bgm/ui_tab_switch.ogg"
    const val UI_DENIED = "audio/default_sfx/ui_and_bgm/ui_denied.ogg"
    const val STINGER_VICTORY = "audio/default_sfx/ui_and_bgm/stinger_victory.ogg"
    const val STINGER_BOSS_WARNING = "audio/default_sfx/ui_and_bgm/stinger_boss_warning.ogg"
    const val BGM_LOBBY = "audio/default_sfx/ui_and_bgm/bgm_lobby_chill.ogg"
    const val BGM_COMBAT_DNB = "audio/default_sfx/ui_and_bgm/bgm_combat_dnb.ogg"
    const val BGM_COMBAT_RUSH = "audio/default_sfx/ui_and_bgm/bgm_combat_rush.ogg"
    const val BGM_HURRY_UP = "audio/default_sfx/ui_and_bgm/bgm_hurry_up.ogg"

    // Horror-Inspired Adaptive Emotional Score Stems & Micro-Stingers (generated offline in score_stems/)
    const val STEM_LOBBY_PULSE = "audio/score_stems/stem_lobby_pulse.ogg"
    const val STEM_STEALTH_DRONE = "audio/score_stems/stem_stealth_drone.ogg"
    const val STEM_TENSION_RISER = "audio/score_stems/stem_tension_riser.ogg"
    const val STEM_COMBAT_DRIVE = "audio/score_stems/stem_combat_drive.ogg"
    const val STEM_PANIC_CLUTCH = "audio/score_stems/stem_panic_clutch.ogg"
    const val SFX_HEARTBEAT = "audio/score_stems/sfx_heartbeat_lubdub.ogg"
    const val SFX_ZONE_SIREN = "audio/score_stems/sfx_zone_siren.ogg"
    const val SFX_TINNITUS_BREATH = "audio/score_stems/sfx_tinnitus_breath.ogg"
    const val SFX_ELIM_SUBDROP = "audio/score_stems/sfx_elim_subdrop.ogg"
    const val STINGER_DEFEAT = "audio/score_stems/sfx_stinger_defeat.ogg"

    val allCorePaths: List<String> = listOf(
        HIT_MARKER, HEADSHOT, KILL_CONFIRM, ARMOR_BREAK, HIT_STUN_ZAP, LOW_AMMO, PLAYER_WARNING,
        DRY_FIRE, BLASTER_DRY_FIRE, SCOPE_ADS, WEAPON_RAISE, MODE_SWITCH,
        MEDKIT_ARMOR_UP, AMMO_PICKUP, EXPLOSION_NEAR, EXPLOSION_HUGE, GRENADE_THROW, QR_SCAN_BEEP,
        DRONE_LASER_FIRE, DRONE_DEATH, DRONE_SHORT_CIRCUIT, ZOMBIE_GROWL, ZOMBIE_HIT,
        UI_CLICK, UI_TAB_SWITCH, UI_DENIED, STINGER_VICTORY, STINGER_BOSS_WARNING,
        BGM_LOBBY, BGM_COMBAT_DNB, BGM_COMBAT_RUSH, BGM_HURRY_UP,
        STEM_LOBBY_PULSE, STEM_STEALTH_DRONE, STEM_TENSION_RISER, STEM_COMBAT_DRIVE, STEM_PANIC_CLUTCH,
        SFX_HEARTBEAT, SFX_ZONE_SIREN, SFX_TINNITUS_BREATH, SFX_ELIM_SUBDROP, STINGER_DEFEAT,
    )
}
