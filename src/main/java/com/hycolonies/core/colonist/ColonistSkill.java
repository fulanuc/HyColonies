package com.hycolonies.core.colonist;

/**
 * The 11 individual RPG skills tracked per colonist.
 * Every skill except INTELLIGENCE has a complementary (+10%/+5% spillover)
 * and an adverse (-10%/-5% drag) skill.
 */
public enum ColonistSkill {
    ATHLETICS("Atletismo", "ATL"),
    DEXTERITY("Destreza", "DES"),
    STRENGTH("Forca", "FOR"),
    AGILITY("Agilidade", "AGI"),
    STAMINA("Vigor", "VIG"),
    MANA("Mana", "MAN"),
    ADAPTABILITY("Adaptabilidade", "ADA"),
    FOCUS("Foco", "FOC"),
    CREATIVITY("Criatividade", "CRI"),
    KNOWLEDGE("Conhecimento", "CON"),
    INTELLIGENCE("Inteligencia", "INT");

    private final String displayName;
    private final String shortCode;

    ColonistSkill(String displayName, String shortCode) {
        this.displayName = displayName;
        this.shortCode = shortCode;
    }

    public String displayName() {
        return displayName;
    }

    public String shortCode() {
        return shortCode;
    }

    public ColonistSkill complementary() {
        return switch (this) {
            case ATHLETICS -> STRENGTH;
            case DEXTERITY -> AGILITY;
            case STRENGTH -> ATHLETICS;
            case AGILITY -> DEXTERITY;
            case STAMINA -> KNOWLEDGE;
            case MANA -> FOCUS;
            case ADAPTABILITY -> CREATIVITY;
            case FOCUS -> MANA;
            case CREATIVITY -> ADAPTABILITY;
            case KNOWLEDGE -> STAMINA;
            case INTELLIGENCE -> null;
        };
    }

    public ColonistSkill adverse() {
        return switch (this) {
            case ATHLETICS -> DEXTERITY;
            case DEXTERITY -> ATHLETICS;
            case STRENGTH -> AGILITY;
            case AGILITY -> STRENGTH;
            case STAMINA -> MANA;
            case MANA -> STAMINA;
            case ADAPTABILITY -> FOCUS;
            case FOCUS -> ADAPTABILITY;
            case CREATIVITY -> KNOWLEDGE;
            case KNOWLEDGE -> CREATIVITY;
            case INTELLIGENCE -> null;
        };
    }
}
