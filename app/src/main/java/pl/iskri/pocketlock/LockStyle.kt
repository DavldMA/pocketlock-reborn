package pl.iskri.pocketlock

enum class LockStyle(val id: String, val labelRes: Int, val unlockKeys: Set<Int>) {
    DOTS("dots", R.string.style_dots, emptySet()),
    WII("wii", R.string.style_wii, ButtonMap.confirmKeys),
    XBOX("xbox", R.string.style_xbox, ButtonMap.confirmKeys),
    PLAYSTATION("playstation", R.string.style_playstation, ButtonMap.confirmKeys),
    ARCADE("arcade", R.string.style_arcade, ButtonMap.startKeys),
    GAMEBOY("gameboy", R.string.style_gameboy, ButtonMap.startKeys);

    val isPrompt: Boolean get() = this != DOTS

    companion object {
        fun fromId(id: String?): LockStyle = entries.firstOrNull { it.id == id } ?: DOTS
    }
}
