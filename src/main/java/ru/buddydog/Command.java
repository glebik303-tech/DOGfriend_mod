package ru.buddydog;

/** Кнопки меню (клавиша H). */
public enum Command {
    WOOD, FOOD, FOLLOW, STAY, COME, SHELTER, GIVE, CALL;

    public String translationKey() {
        return "buddydog.cmd." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
