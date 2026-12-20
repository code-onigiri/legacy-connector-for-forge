package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;

/** 1.12.2's sound events, playing the hosted 1.7.10 version's sounds. */
public final class ModSounds {
    public static final SoundEvent airRod = sound("airRod");
    public static final SoundEvent agricarnation = sound("agricarnation");
    public static final SoundEvent altarCraft = sound("altarCraft");
    public static final SoundEvent babylonAttack = sound("babylonAttack");
    public static final SoundEvent babylonSpawn = sound("babylonSpawn");
    public static final SoundEvent bellows = sound("bellows");
    public static final SoundEvent bifrostRod = sound("bifrostRod");
    public static final SoundEvent blackLotus = sound("blackLotus");
    public static final SoundEvent dash = sound("dash");
    public static final SoundEvent ding = sound("ding");
    public static final SoundEvent divaCharm = sound("divaCharm");
    public static final SoundEvent divinationRod = sound("divinationRod");
    public static final SoundEvent doit = sound("doit");
    public static final SoundEvent enchanterFade = sound("enchanterBlock");
    public static final SoundEvent enchanterForm = sound("enchanterBlock");
    public static final SoundEvent enchanterEnchant = sound("enchanterEnchant");
    public static final SoundEvent endoflame = sound("endoflame");
    public static final SoundEvent equipBauble = sound("equipBauble");
    public static final SoundEvent gaiaTrap = sound("gaiaTrap");
    public static final SoundEvent goldenLaurel = sound("goldenLaurel");
    public static final SoundEvent holyCloak = sound("holyCloak");
    public static final SoundEvent laputaStart = sound("laputaStart");
    public static final SoundEvent lexiconOpen = sound("lexiconOpen");
    public static final SoundEvent lexiconPage = sound("lexiconPage");
    public static final SoundEvent lightRelay = sound("lightRelay");
    public static final SoundEvent manaBlaster = sound("manaBlaster");
    public static final SoundEvent manaPoolCraft = sound("manaPoolCraft");
    public static final SoundEvent missile = sound("missile");
    public static final SoundEvent orechid = sound("orechid");
    public static final SoundEvent potionCreate = sound("potionCreate");
    public static final SoundEvent runeAltarCraft = sound("runeAltarCraft");
    public static final SoundEvent runeAltarStart = sound("runeAltarStart");
    public static final SoundEvent spreaderFire = sound("spreaderFire");
    public static final SoundEvent starcaller = sound("starcaller");
    public static final SoundEvent terraBlade = sound("terraBlade");
    public static final SoundEvent terraformRod = sound("terraformRod");
    public static final SoundEvent terraPickMode = sound("terraPickMode");
    public static final SoundEvent terrasteelCraft = sound("terrasteelCraft");
    public static final SoundEvent thermalily = sound("thermalily");
    public static final SoundEvent unholyCloak = sound("unholyCloak");
    public static final SoundEvent way = sound("way");
    public static final SoundEvent gaiaMusic1 = sound("music.gaia1");
    public static final SoundEvent gaiaMusic2 = sound("music.gaia2");

    private ModSounds() {}

    private static SoundEvent sound(String name) {
        return new SoundEvent(new ResourceLocation("botania", name));
    }
}
