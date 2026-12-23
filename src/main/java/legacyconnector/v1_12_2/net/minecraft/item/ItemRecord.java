package legacyconnector.v1_12_2.net.minecraft.item;

import java.util.HashMap;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.util.SoundEvent;

/**
 * 1.12.2 music discs: a sound and a display name, looked up by sound. Playing one in a modern jukebox needs a data-driven jukebox song,
 * which legacy discs do not register, so a jukebox does not take them.
 */
public class ItemRecord extends Item {
    private static final Map<SoundEvent, ItemRecord> RECORDS = new HashMap<>();
    private final SoundEvent sound;
    private final String displayName;

    protected ItemRecord(String recordName, SoundEvent soundIn) {
        this.displayName = "item.record." + recordName + ".desc";
        this.sound = soundIn;
        this.maxStackSize = 1;
        setCreativeTab(legacyconnector.v1_12_2.net.minecraft.creativetab.CreativeTabs.MISC);
        synchronized (RECORDS) {
            RECORDS.put(soundIn, this);
        }
    }

    public static java.util.List<ItemRecord> mcc$all() {
        synchronized (RECORDS) {
            return new java.util.ArrayList<>(RECORDS.values());
        }
    }

    public String mcc$descriptionKey() {
        return displayName;
    }

    public String getRecordNameLocal() {
        return legacyconnector.v1_12_2.net.minecraft.util.text.translation.I18n.translateToLocal(displayName);
    }

    public SoundEvent getSound() {
        if (mcc$recordName == null) return sound;
        // a 1.8 disc: asked when it is played, as 1.8 did (the mod's answer may need fields its constructor sets)
        var at = getRecordResource("records." + mcc$recordName);
        return at == null || at.getResourcePath().equals("records." + mcc$recordName) && "minecraft".equals(at.getNamespace()) ? sound : new SoundEvent(at);
    }

    public static ItemRecord getBySound(SoundEvent soundIn) {
        if (soundIn == null) return null;
        synchronized (RECORDS) {
            ItemRecord known = RECORDS.get(soundIn);
            if (known != null || soundIn.getSoundName() == null) return known;
            // another object of the same sound (a vanilla disc is made on first use, with a sound object of its own)
            for (var e : RECORDS.entrySet()) {
                if (e.getKey() != null && soundIn.getSoundName().equals(e.getKey().getSoundName())) return e.getValue();
            }
            return null;
        }
    }

    /** 1.8's {@code recordName}: the name the disc was made with. */
    public String mcc$recordName() {
        return mcc$recordName != null ? mcc$recordName : displayName.substring("item.record.".length(), displayName.length() - ".desc".length());
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.RARE;
    }

    /** A disc names its sound ({@code records.<name>}), which {@link #getRecordResource} may place in the mod's own assets. */
    protected ItemRecord(String name) {
        this(name, new SoundEvent(new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation("records." + name)));
        mcc$recordName = name;
    }

    private String mcc$recordName;

    /** 1.8 Forge: where the sound of the name is. */
    public legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation getRecordResource(String name) {
        return new legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation(name);
    }
}
