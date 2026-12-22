package legacyconnector.v1_7_10.net.minecraft.item;

import static dev.modding.legacyconnector.core.data.CompatComponents.LEGACY_META_KEY;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTBase;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagList;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;
import legacyconnector.v1_7_10.net.minecraft.world.World;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge;

/**
 * Legacy item stack as a <em>live view</em> over a modern {@link net.minecraft.world.item.ItemStack}.
 *
 * <p>1.7.10 code mutates stacks through public fields ({@code stack.stackSize--}). Those fields are declared here
 * so legacy code links, but the loader rewrites every access to the {@code mcc$get$/mcc$set$} accessors below,
 * which read and write the modern stack - so decrementing a stack taken from a player's inventory really
 * decrements it. Shim code itself must use {@link #mcc$count()} / {@link #mcc$setCount(int)}.</p>
 *
 * <p>Metadata/damage: for damageable items the legacy damage is the modern {@code DAMAGE} component; for items
 * with subtypes it selects the flattened modern item variant (or the {@code legacyconnector:legacy_meta} component for
 * subtypes that were never registered as variants). NBT lives in the {@code CUSTOM_DATA} component.</p>
 */
@com.google.gson.annotations.JsonAdapter(dev.modding.legacyconnector.v1_7_10.bridge.LegacyGson1710.ItemStackAdapter.class)
public final class ItemStack {
    /** The "#.###" format vanilla uses for attribute values in tooltips (mods reflect it by its SRG name). */
    public static final java.text.DecimalFormat field_111284_a = new java.text.DecimalFormat("#.###");

    /** Phantom: accesses are redirected to {@link #mcc$get$stackSize}. */
    @Deprecated
    public int stackSize;
    /** Phantom: accesses are redirected to {@link #mcc$get$stackTagCompound}. */
    @Deprecated
    public NBTTagCompound stackTagCompound;
    /** Phantom: accesses are redirected to {@link #mcc$get$itemDamage}. */
    @Deprecated
    public int itemDamage;
    public int animationsToGo;

    private net.minecraft.world.item.ItemStack mcc$stack;
    private Item mcc$item;
    /** Set for views of a modern stack someone else holds (a slot's); their modern stack is never replaced. */
    private boolean mcc$wrapped;
    private NBTTagCompound mcc$tagView;
    private CompoundTag mcc$tagSource;

    public ItemStack(Block block) {
        this(block, 1);
    }

    public ItemStack(Block block, int count) {
        this(block, count, 0);
    }

    public ItemStack(Block block, int count, int meta) {
        this(Item.getItemFromBlock(block), count, meta);
        if (mcc$item == null && block != null) {
            // 1.5.2 and 1.6.4 stacks held the block's id and bound the item when used, so mods build recipe results from blocks they register later
            mcc$deferredBlock = block;
            mcc$deferredCount = count;
            mcc$deferredMeta = meta;
        }
    }

    /** A block whose item was not registered when the stack was made (see {@link #mcc$resolveDeferred}). */
    private Block mcc$deferredBlock;
    private int mcc$deferredCount;
    private int mcc$deferredMeta;

    /** The block of a stack whose item does not exist yet (the block was not registered): its id is the block's id in 1.4.7 to 1.6.4. */
    public Block mcc$pendingBlock() {
        return mcc$deferredBlock;
    }

    /** Binds the item of a stack made from a block that had none yet, once the block's item exists. */
    private void mcc$resolveDeferred() {
        Block block = mcc$deferredBlock;
        if (block == null) return;
        Item item = Item.getItemFromBlock(block);
        if (item == null) return;
        mcc$deferredBlock = null;
        mcc$item = item;
        mcc$stack = ItemBridge.toModern(item, mcc$deferredCount, Math.max(0, mcc$deferredMeta));
        mcc$keepCount(mcc$deferredCount, mcc$deferredMeta);
        // a tag set while there was no item yet: Forestry tells its farm blocks of different materials apart by it (#382)
        NBTTagCompound tag = mcc$looseTag;
        if (tag != null) {
            mcc$looseTag = null;
            setTagCompound(tag);
        }
    }

    public ItemStack(Item item) {
        this(item, 1);
    }

    public ItemStack(Item item, int count) {
        this(item, count, 0);
    }

    public ItemStack(Item item, int count, int meta) {
        this.mcc$item = item;
        this.mcc$stack = ItemBridge.toModern(item, count, Math.max(0, meta)); // 1.7.10 clamps a negative damage to 0 (Traincraft's NEI handler loops forever on a damage of -1)
        // A stack of size 0 is the empty modern stack, which has no damage: mods that name their subtypes build "new ItemStack(block, 0, meta)" keys
        // for LanguageRegistry.addName (Xycraft), and every subtype got the damage 0 name.
        if (count <= 0 && meta > 0) mcc$emptiedMeta = meta;
        mcc$keepCount(count, meta);
        // the wildcard (OreDictionary.WILDCARD_VALUE) is no brewing value: it stays the wildcard (Thaumcraft's aspect lookup of
        // new ItemStack(potion, 1, 32767) read back another value and recursed until the stack overflowed)
        if (meta >= 0 && meta != Short.MAX_VALUE && mcc$stack.is(net.minecraft.world.item.Items.POTION)) {
            // a 1.7.10 potion is a damage value (the brewing bits): the modern potion with those effects
            var potion = dev.modding.legacyconnector.v1_7_10.bridge.Brewing1710.stackOf(meta);
            if (!potion.isEmpty()) {
                potion.setCount(mcc$stack.getCount());
                mcc$stack = potion;
            }
        }
    }

    private ItemStack(net.minecraft.world.item.ItemStack modern, Item legacy) {
        this.mcc$stack = modern;
        this.mcc$item = legacy;
    }

    /** The view must survive unrelated inventory reads, even after its stack reaches zero. */
    public interface ViewHolder {
        ItemStack legacyconnector$getView1710();
        void legacyconnector$setView1710(ItemStack view);
    }

    /**
     * Wraps a modern stack without copying. Returns null for empty stacks (legacy code expects null), except for a stack legacy code
     * just decremented to 0 through a view of it: 1.7.10 kept that object in the slot until the caller removed it, and mods fetch it
     * again to check ({@code player.getCurrentEquippedItem().stackSize--; if (player.getCurrentEquippedItem().stackSize == 0)},
     * Thaumcraft's pedestal), so the same view comes back with stackSize 0. A stack wrapped again while its last view still views it
     * gets that view back (one legacy object per stack, as in 1.7.10).
     */
    public static ItemStack mcc$wrap(net.minecraft.world.item.ItemStack modern) {
        if (modern == null || modern == net.minecraft.world.item.ItemStack.EMPTY) return null;
        ViewHolder holder = (ViewHolder) (Object) modern;
        ItemStack known = holder.legacyconnector$getView1710();
        // setItem, setItemDamage or readFromNBT can redirect a view to another stack.
        if (known != null && known.mcc$stack == modern) return known;
        if (modern.isEmpty()) return null;
        ItemStack view = new ItemStack(modern, ItemBridge.legacyItemOf(modern));
        view.mcc$wrapped = true;
        holder.legacyconnector$setView1710(view);
        return view;
    }

    /** Modern stack backing this view (shared, not a copy). */
    public net.minecraft.world.item.ItemStack mcc$modern() {
        if (mcc$deferredBlock != null) mcc$resolveDeferred();
        if (!mcc$wrapped) mcc$stack = ItemBridge.upgradeVariant(mcc$item, mcc$stack);
        return mcc$stack;
    }

    public static net.minecraft.world.item.ItemStack mcc$toModern(ItemStack legacy) {
        return legacy == null ? net.minecraft.world.item.ItemStack.EMPTY : legacy.mcc$modern();
    }

    // ------------------------------------------------------------------ virtual fields

    public static int mcc$get$stackSize(ItemStack s) {
        return s.mcc$count();
    }

    public static void mcc$set$stackSize(ItemStack s, int value) {
        s.mcc$setCount(value);
    }

    public static int mcc$get$itemDamage(ItemStack s) {
        return s.mcc$legacyDamage(); // the field itself, as the Forge hooks' defaults read it
    }

    public static void mcc$set$itemDamage(ItemStack s, int value) {
        s.mcc$setLegacyDamage(value);
    }

    public static NBTTagCompound mcc$get$stackTagCompound(ItemStack s) {
        return s.getTagCompound();
    }

    public static void mcc$set$stackTagCompound(ItemStack s, NBTTagCompound tag) {
        s.setTagCompound(tag);
    }

    /**
     * The count of a stack whose item the modern game has no item for (fire, water and other blocks that were items too in 1.7.10), -1 for any
     * other stack. Its modern stack is air, which always counts 0, and mods divide by the count they gave (GregTech's recycling recipes).
     */
    private int mcc$countWithoutItem = -1;

    private void mcc$keepCount(int count, int meta) {
        mcc$countWithoutItem = mcc$item != null && count > 0 && mcc$stack.isEmpty() ? count : -1;
        if (mcc$countWithoutItem >= 0 && meta > 0) mcc$emptiedMeta = meta;
    }

    public int mcc$count() {
        return mcc$countWithoutItem >= 0 ? mcc$countWithoutItem : mcc$stack.getCount();
    }

    public void mcc$setCount(int count) {
        if (mcc$countWithoutItem >= 0) {
            mcc$countWithoutItem = Math.max(count, 0);
            return;
        }
        if (count <= 0 && mcc$stack.isEmpty()) return;
        if (count <= 0) {
            // A modern stack of 0 reads as empty: no components, no item. 1.7.10 kept the tag and damage of a stack used up
            // to 0, and mods read them afterwards (Witchery's thrown brew keeps the bottle it was thrown from, decremented to
            // 0 in survival, and applies its effects from the bottle's tag on impact). Keep them on this view.
            mcc$looseTag = getTagCompound();
            mcc$emptiedMeta = getItemDamage();
        }
        boolean revive = count > 0 && mcc$stack.isEmpty() && mcc$emptiedMeta >= 0;
        mcc$stack.setCount(count);
        if (revive && !mcc$stack.isEmpty()) {
            int meta = mcc$emptiedMeta;
            mcc$emptiedMeta = -1;
            if (getItemDamage() != meta) mcc$setLegacyDamage(meta);
        }
    }

    /** The damage retained or assigned at count zero (see {@link #mcc$setCount}); -1 otherwise. */
    private int mcc$emptiedMeta = -1;

    // ------------------------------------------------------------------ identity

    public Item getItem() {
        if (mcc$item == null && mcc$deferredBlock != null) mcc$resolveDeferred();
        return mcc$item;
    }

    public void setItem(Item item) {
        int count = mcc$count();
        int damage = getItemDamage();
        net.minecraft.world.item.ItemStack replacement = ItemBridge.toModern(item, count, damage);
        if (!mcc$stack.isEmpty() && !replacement.isEmpty()) {
            Integer meta = dev.modding.legacyconnector.core.data.CompatComponents.getLegacyMeta(replacement);
            if (mcc$stack.hasTag()) replacement.setTag(mcc$stack.getTag().copy());
            if (meta != null) dev.modding.legacyconnector.core.data.CompatComponents.setLegacyMeta(replacement, meta);
            else dev.modding.legacyconnector.core.data.CompatComponents.removeLegacyMeta(replacement);
        }
        if (mcc$wrapped && !mcc$stack.isEmpty() && !replacement.isEmpty()) {
            // a view of the stack a slot holds: change that stack, as 1.7.10 did (the slot keeps no copy)
            ItemBridge.adoptInPlace(mcc$stack, replacement);
            this.mcc$item = item;
            return;
        }
        this.mcc$item = item;
        this.mcc$stack = replacement;
        mcc$keepCount(count, damage);
    }

    /** Inside this stack's own Item damage hook: a hook that reads the stack's damage gets the field (no endless recursion). */
    private boolean mcc$inDamageHook;

    /**
     * Forge 1.7.10: the item's {@code getDamage(stack)}, so items that keep their wear elsewhere (an energy tool's charge) answer it.
     * {@link #mcc$legacyDamage} is the stored value the hook's default returns.
     */
    public int getItemDamage() {
        if (mcc$item == null || mcc$inDamageHook) return mcc$legacyDamage();
        mcc$inDamageHook = true;
        try {
            return mcc$item.getDamage(this);
        } finally {
            mcc$inDamageHook = false;
        }
    }

    /** The stored damage or metadata (1.7.10's itemDamage field). */
    public int mcc$legacyDamage() {
        if (mcc$item == null && mcc$deferredBlock != null) {
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) return Math.max(0, mcc$deferredMeta);
        }
        if (mcc$emptiedMeta >= 0 && mcc$stack.isEmpty()) return mcc$emptiedMeta;
        return ItemBridge.legacyDamage(mcc$item, mcc$stack);
    }

    public int getItemDamageForDisplay() {
        if (mcc$item == null || mcc$inDamageHook) return mcc$legacyDamage();
        mcc$inDamageHook = true;
        try {
            return mcc$item.getDisplayDamage(this);
        } finally {
            mcc$inDamageHook = false;
        }
    }

    /** Forge 1.7.10: the item's {@code setDamage(stack, damage)}, so items that turn wear into a drained charge do. */
    public void setItemDamage(int damage) {
        if (mcc$item == null || mcc$inDamageHook) {
            mcc$setLegacyDamage(damage);
            return;
        }
        mcc$inDamageHook = true;
        try {
            mcc$item.setDamage(this, damage);
        } finally {
            mcc$inDamageHook = false;
        }
    }

    /** Stores damage or metadata (1.7.10's itemDamage field). */
    public void mcc$setLegacyDamage(int damage) {
        if (mcc$item == null && mcc$deferredBlock != null) {
            // a stack of a block with no item yet keeps its metadata for when it binds (Thermal Expansion's sawmill sets it per Forestry log, #382)
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) {
                mcc$deferredMeta = Math.max(0, damage);
                return;
            }
        }
        if (mcc$countWithoutItem >= 0) {
            mcc$stack = ItemBridge.toModern(mcc$item, mcc$countWithoutItem, Math.max(0, damage)); // another subtype may have a modern item
            mcc$emptiedMeta = Math.max(0, damage);
            if (!mcc$stack.isEmpty()) mcc$countWithoutItem = -1;
            return;
        }
        // Non-consumed recipe catalysts (e.g. programmed circuits) are configured after setting the count to zero.
        if (mcc$item != null && mcc$stack.isEmpty()) {
            mcc$emptiedMeta = Math.max(0, damage);
            return;
        }
        net.minecraft.world.item.ItemStack result = ItemBridge.withLegacyDamage(mcc$item, mcc$stack, Math.max(0, damage));
        if (mcc$wrapped && result != mcc$stack && !mcc$stack.isEmpty() && !result.isEmpty()) {
            // another subtype of a stack a slot holds: the slot's stack becomes it (a copy would leave the slot unchanged)
            ItemBridge.adoptInPlace(mcc$stack, result);
            return;
        }
        mcc$stack = result;
    }

    public int mcc$rawDamage() {
        return mcc$stack.getDamageValue();
    }

    public void mcc$setRawDamage(int damage) {
        mcc$stack.setDamageValue(damage);
    }

    public int getMaxDamage() {
        return mcc$item == null ? 0 : mcc$item.getMaxDamage(this);
    }

    public boolean isItemStackDamageable() {
        return mcc$item != null && mcc$item.getMaxDamage() > 0 && (!mcc$item.getHasSubtypes());
    }

    public boolean isItemDamaged() {
        if (!isItemStackDamageable()) return false;
        if (mcc$inDamageHook) return mcc$legacyDamage() > 0;
        mcc$inDamageHook = true;
        try {
            return mcc$item.isDamaged(this);
        } finally {
            mcc$inDamageHook = false;
        }
    }

    public boolean getHasSubtypes() {
        return mcc$item != null && mcc$item.getHasSubtypes();
    }

    public int getMaxStackSize() {
        return mcc$item == null ? 64 : mcc$item.getItemStackLimit(this);
    }

    public boolean isStackable() {
        return getMaxStackSize() > 1 && (!isItemStackDamageable() || !isItemDamaged());
    }

    public boolean attemptDamageItem(int amount, Random random) {
        if (!isItemStackDamageable()) return false;
        // added as a long and stopped just past breaking: a huge amount wrapped negative and repaired the item
        int damage = (int) Math.min((long) getItemDamage() + amount, (long) getMaxDamage() + 1);
        setItemDamage(damage);
        return damage > getMaxDamage();
    }

    public void damageItem(int amount, EntityLivingBase entity) {
        if (entity instanceof EntityPlayer player && player.capabilities.mcc$creative()) return;
        if (isItemStackDamageable() && attemptDamageItem(amount, entity.getRNG())) {
            entity.renderBrokenItemStack(this);
            mcc$setCount(mcc$count() - 1);
            if (mcc$count() < 0) mcc$setCount(0);
            setItemDamage(0);
        }
    }

    // ------------------------------------------------------------------ NBT

    /**
     * 1.7.10 kept a stack's tag apart from its item. A stack with no usable modern item (the item is null or was never
     * registered) is empty in the modern game and cannot hold components, so a tag set on it is kept here.
     */
    private NBTTagCompound mcc$looseTag;

    // Metadata is the legacy damage value, not an NBT constraint on a recipe ingredient.
    private CompoundTag mcc$visibleData() {
        CompoundTag data = mcc$stack.getTag();
        // Modern stacks start with Damage:0. Legacy gear initializes its settings only on an untagged stack.
        if (data != null && data.size() == 1 && (data.contains(LEGACY_META_KEY)
                || data.contains("Damage", 3) && data.getInt("Damage") == 0 && mcc$stack.isDamageableItem())
                && !(mcc$tagView != null && data.equals(mcc$tagSource))) return null;
        return data;
    }

    public boolean hasTagCompound() {
        // Legacy mods attach an empty compound, then populate it through stackTagCompound.
        return mcc$visibleData() != null || (mcc$stack.isEmpty() && mcc$looseTag != null);
    }

    public NBTTagCompound getTagCompound() {
        CompoundTag data = mcc$visibleData();
        if (data == null) {
            if (mcc$stack.isEmpty() && mcc$looseTag != null) return mcc$looseTag;
            mcc$tagView = null;
            mcc$tagSource = null;
            return null;
        }
        if (mcc$tagView == null || !java.util.Objects.equals(mcc$tagSource, data)) {
            CompoundTag copy = data.copy();
            copy.remove(LEGACY_META_KEY);
            NBTTagCompound view = new NBTTagCompound(copy);
            CompoundTag[] base = {data.copy()};
            view.mcc$setChangeListener(() -> mcc$writeTag(view, base));
            mcc$tagView = view;
            mcc$tagSource = base[0];
        }
        return mcc$tagView;
    }

    public void setTagCompound(NBTTagCompound tag) {
        if (tag == null) {
            mcc$replaceData(null);
            mcc$tagView = null;
            mcc$tagSource = null;
            mcc$looseTag = null;
            return;
        }
        if (mcc$stack.isEmpty()) {
            mcc$looseTag = tag;
            return;
        }
        CompoundTag[] base = {null};
        tag.mcc$setChangeListener(() -> mcc$writeTag(tag, base));
        mcc$tagView = tag;
        mcc$writeTag(tag, base);
    }

    private void mcc$replaceData(CompoundTag data) {
        CompoundTag current = mcc$stack.getTag();
        if (current != null && current.contains(LEGACY_META_KEY)) {
            if (data == null) data = new CompoundTag();
            data.put(LEGACY_META_KEY, current.get(LEGACY_META_KEY));
        } else if (data != null) {
            data.remove(LEGACY_META_KEY);
        }
        mcc$stack.setTag(data);
    }

    private void mcc$writeTag(NBTTagCompound tag, CompoundTag[] base) {
        CompoundTag raw = tag.mcc$modern();
        String key = dev.modding.legacyconnector.v1_7_10.bridge.ComponentCarrier.KEY;
        CompoundTag current = mcc$stack.getTag();
        if (base[0] != null && !java.util.Objects.equals(current, base[0])) {
            raw = mcc$merge(tag, base[0], raw, current, key);
        }
        mcc$replaceData(raw == null ? null : raw.copy()); // an empty compound stays: mods attach one and read it back at once
        CompoundTag stored = mcc$stack.getTag();
        base[0] = stored == null ? null : stored.copy();
        mcc$tagSource = base[0];
        if (tag.hasKey("CustomPotionEffects", 9)) dev.modding.legacyconnector.v1_7_10.bridge.Brewing1710.syncCustomEffects(this);
        if (tag.hasKey("ench", 9)) ItemBridge.syncEnchantments(this, false);
        if (tag.hasKey("StoredEnchantments", 9)) ItemBridge.syncEnchantments(this, true);
        if (mcc$stack.is(net.minecraft.world.item.Items.WRITTEN_BOOK)) mcc$syncWrittenBook(tag);
    }

    private static CompoundTag mcc$merge(NBTTagCompound tag, CompoundTag base, CompoundTag own, CompoundTag current, String carrierKey) {
        CompoundTag merged = current == null ? new CompoundTag() : current.copy();
        java.util.Set<String> keys = new java.util.HashSet<>(base.getAllKeys());
        keys.addAll(own.getAllKeys());
        for (String k : keys) {
            net.minecraft.nbt.Tag mine = own.get(k);
            if (java.util.Objects.equals(base.get(k), mine)) continue;
            if (mine == null) merged.remove(k);
            else merged.put(k, mine.copy());
        }
        CompoundTag back = tag.mcc$modern();
        for (String k : merged.getAllKeys()) {
            if (!k.equals(LEGACY_META_KEY) && !java.util.Objects.equals(back.get(k), merged.get(k))) back.put(k, merged.get(k).copy());
        }
        for (String k : new java.util.ArrayList<>(back.getAllKeys())) {
            if (!k.equals(carrierKey) && !merged.contains(k)) back.remove(k);
        }
        return merged;
    }

    private void mcc$syncWrittenBook(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("title", 8) || !tag.hasKey("author", 8) || !tag.hasKey("pages", 9)) return;
        NBTTagList pages = tag.getTagList("pages", 8);
        ListTag converted = new ListTag();
        for (int i = 0; i < pages.tagCount(); i++) {
            String raw = pages.getStringTagAt(i);
            if (!raw.startsWith("{") && !raw.startsWith("[") && !raw.startsWith("\"")) {
                converted.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(raw))));
            } else {
                converted.add(StringTag.valueOf(raw));
            }
        }
        CompoundTag out = mcc$stack.getOrCreateTag();
        out.putString("title", tag.getString("title"));
        out.putString("author", tag.getString("author"));
        out.putInt("generation", Math.max(0, Math.min(3, tag.getInteger("generation"))));
        out.put("pages", converted);
    }

    /** AM2's inscription slot already holds a written book, so finish that stack in place. */
    public static ItemStack mcc$finishWrittenBook(ItemStack book, String title, String author) {
        NBTTagCompound tag = book.getTagCompound();
        tag.setString("title", title);
        tag.setString("author", author);
        return book;
    }

    public void setTagInfo(String key, NBTBase value) {
        NBTTagCompound tag = getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            setTagCompound(tag);
        }
        tag.setTag(key, value);
    }

    public NBTTagList getEnchantmentTagList() {
        NBTTagCompound tag = getTagCompound();
        if (tag != null && tag.hasKey("ench", 9)) return tag.getTagList("ench", 10);
        NBTTagList modern = ItemBridge.legacyEnchantments(mcc$stack);
        if (modern != null) return modern;
        // 1.7.10 answered stackTagCompound.getTagList("ench", 10): an empty list for any stack with a tag, null only without one
        // (mods check hasTagCompound() and then loop over the list)
        return tag == null ? null : tag.getTagList("ench", 10);
    }

    /** Legacy {@code ench} tag entry; custom enchantments have no modern equivalent, so the tag is the source of truth. */
    public void addEnchantment(legacyconnector.v1_7_10.net.minecraft.enchantment.Enchantment enchantment, int level) {
        NBTTagCompound tag = getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            setTagCompound(tag);
        }
        if (!tag.hasKey("ench", 9)) tag.setTag("ench", new NBTTagList());
        NBTTagList list = tag.getTagList("ench", 10);
        NBTTagCompound entry = new NBTTagCompound();
        entry.setShort("id", (short) enchantment.effectId);
        entry.setShort("lvl", (short) level);
        list.appendTag(entry);
        tag.setTag("ench", list);
        setTagCompound(tag);
        ItemBridge.syncEnchantments(this, false);
    }

    public boolean isItemEnchanted() {
        NBTTagList list = getEnchantmentTagList();
        return mcc$stack.isEnchanted() || (list != null && list.tagCount() > 0);
    }

    public boolean isItemEnchantable() {
        return mcc$stack.isEnchantable();
    }

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        ItemBridge.writeLegacyNBT(this, nbt);
        return nbt;
    }

    public void readFromNBT(NBTTagCompound nbt) {
        ItemStack read = loadItemStackFromNBT(nbt);
        if (read != null) {
            this.mcc$item = read.mcc$item;
            this.mcc$stack = read.mcc$stack;
            this.mcc$tagView = null;
        }
    }

    public static ItemStack loadItemStackFromNBT(NBTTagCompound nbt) {
        ItemStack read = ItemBridge.readLegacyNBT(nbt);
        var site = dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.STACK_READ; // coremod hook site (no-op unless listed)
        if (read != null && site.listed() && site.active()) site.fire(read, nbt);
        return read;
    }

    // ------------------------------------------------------------------ names, display

    public String getUnlocalizedName() {
        return mcc$item == null ? "item.null" : mcc$item.getUnlocalizedName(this);
    }

    public String getDisplayName() {
        if (mcc$stack.hasCustomHoverName()) return mcc$stack.getHoverName().getString();
        String named = dev.modding.legacyconnector.v1_7_10.adapter.ItemCallbacks.mcc$legacyDisplayName(mcc$stack);
        if (named != null) return named;
        return mcc$item == null ? "" : mcc$item.getItemStackDisplayName(this);
    }

    public ItemStack setStackDisplayName(String name) {
        mcc$stack.setHoverName(Component.literal(name));
        return this;
    }

    public void func_135074_t() {
        mcc$stack.resetHoverName();
    }

    public boolean hasDisplayName() {
        return mcc$stack.hasCustomHoverName();
    }

    public EnumRarity getRarity() {
        EnumRarity own = mcc$item == null ? EnumRarity.common : mcc$item.getRarity(this);
        var site = dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.ITEM_RARITY; // coremod hook site (no-op unless listed)
        return site.listed() && site.active() && site.replace(own, this) instanceof EnumRarity answer ? answer : own;
    }

    public boolean hasEffect() {
        return mcc$item != null && mcc$item.hasEffect(this);
    }

    public IIcon getIconIndex() {
        return mcc$item == null ? null : mcc$item.getIconIndex(this);
    }

    public int getItemSpriteNumber() {
        return mcc$item == null ? 0 : mcc$item.getSpriteNumber();
    }

    public List<String> getTooltip(EntityPlayer player, boolean advanced) {
        List<String> list = new ArrayList<>();
        list.add(getDisplayName());
        if (mcc$item != null) mcc$item.addInformation(this, player, list, advanced);
        return list;
    }

    public int getRepairCost() {
        return mcc$stack.getBaseRepairCost();
    }

    public void setRepairCost(int cost) {
        mcc$stack.setRepairCost(cost);
    }

    // ------------------------------------------------------------------ behaviour delegation

    public boolean tryPlaceItemIntoWorld(EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ) {
        return mcc$item != null && mcc$item.onItemUse(this, player, world, x, y, z, side, hitX, hitY, hitZ);
    }

    public float getStrVsBlock(Block block) {
        return mcc$item == null ? 1.0F : mcc$item.getStrVsBlock(this, block);
    }

    public ItemStack useItemRightClick(World world, EntityPlayer player) {
        return mcc$item == null ? this : mcc$item.onItemRightClick(this, world, player);
    }

    public ItemStack onFoodEaten(World world, EntityPlayer player) {
        return mcc$item == null ? this : mcc$item.onEaten(this, world, player);
    }

    public void onPlayerStoppedUsing(World world, EntityPlayer player, int count) {
        if (mcc$item != null) mcc$item.onPlayerStoppedUsing(this, world, player, count);
    }

    public EnumAction getItemUseAction() {
        return mcc$item == null ? EnumAction.none : mcc$item.getItemUseAction(this);
    }

    public int getMaxItemUseDuration() {
        return mcc$item == null ? 0 : mcc$item.getMaxItemUseDuration(this);
    }

    public void hitEntity(EntityLivingBase target, EntityPlayer attacker) {
        if (mcc$item != null && mcc$item.hitEntity(this, target, attacker)) attacker.mcc$addStat("useItem");
    }

    public boolean interactWithEntity(EntityPlayer player, EntityLivingBase entity) {
        return mcc$item != null && mcc$item.itemInteractionForEntity(this, player, entity);
    }

    public void onCrafting(World world, EntityPlayer player, int amount) {
        if (mcc$item != null) mcc$item.onCreated(this, world, player);
    }

    public void updateAnimation(World world, legacyconnector.v1_7_10.net.minecraft.entity.Entity entity, int slot, boolean current) {
        if (animationsToGo > 0) animationsToGo--;
        if (mcc$item != null) mcc$item.onUpdate(this, world, entity, slot, current);
    }

    // ------------------------------------------------------------------ copies and comparisons

    public ItemStack copy() {
        if (mcc$deferredBlock != null) {
            mcc$resolveDeferred();
            if (mcc$deferredBlock != null) {
                ItemStack c = new ItemStack(net.minecraft.world.item.ItemStack.EMPTY, null);
                c.mcc$deferredBlock = mcc$deferredBlock;
                c.mcc$deferredCount = mcc$deferredCount;
                c.mcc$deferredMeta = mcc$deferredMeta;
                if (mcc$looseTag != null) c.mcc$looseTag = (NBTTagCompound) mcc$looseTag.copy();
                return c;
            }
        }
        if (mcc$item != null && mcc$stack.isEmpty()) {
            // A stack used up to 0 still has its item in 1.7.10, and mods copy it and set the count back (Botania's apothecary decrements the
            // thrown petal, then stores a copy with stackSize 1): the modern copy of an empty stack is the shared empty stack, which kept the copy at 0.
            ItemStack c = new ItemStack(ItemBridge.toModern(mcc$item, 1, getItemDamage()), mcc$item);
            NBTTagCompound tag = getTagCompound();
            if (tag != null) c.setTagCompound((NBTTagCompound) tag.copy());
            c.mcc$setCount(0);
            if (mcc$countWithoutItem >= 0) {
                c.mcc$countWithoutItem = mcc$countWithoutItem;
                c.mcc$emptiedMeta = mcc$emptiedMeta;
            }
            return c;
        }
        return new ItemStack(ItemBridge.upgradeVariant(mcc$item, mcc$stack.copy()), mcc$item);
    }

    /**
     * The modern stack to draw for this stack. 1.7.10 drew a stack of size 0 like any other (its item and damage), and mods show
     * entries that way (Applied Energistics' craftable terminal entries); the modern stack of size 0 is empty and draws nothing, so
     * such a stack draws as a stack of one.
     */
    public net.minecraft.world.item.ItemStack mcc$displayStack() {
        net.minecraft.world.item.ItemStack modern = mcc$modern();
        if (!modern.isEmpty() || getItem() == null || mcc$count() < 0) return modern;
        net.minecraft.world.item.ItemStack shown = copy().mcc$stack;
        if (shown == net.minecraft.world.item.ItemStack.EMPTY) return modern;
        shown.setCount(1);
        return shown.isEmpty() ? modern : shown;
    }

    public static ItemStack copyItemStack(ItemStack stack) {
        return stack == null ? null : stack.copy();
    }

    public ItemStack splitStack(int amount) {
        if (mcc$countWithoutItem >= 0) {
            ItemStack part = copy();
            part.mcc$countWithoutItem = Math.max(0, Math.min(amount, mcc$countWithoutItem));
            mcc$countWithoutItem -= part.mcc$countWithoutItem;
            return part;
        }
        net.minecraft.world.item.ItemStack split = mcc$stack.copyWithCount(Math.min(amount, Math.max(mcc$count(), 0)));
        mcc$setCount(mcc$count() - split.getCount());
        return new ItemStack(split, mcc$item);
    }

    public boolean isItemEqual(ItemStack other) {
        return other != null && mcc$item == other.mcc$item && getItemDamage() == other.getItemDamage();
    }

    public boolean isItemStackEqual(ItemStack other) {
        return other != null && mcc$count() == other.mcc$count() && isItemEqual(other) && areItemStackTagsEqual(this, other);
    }

    public static boolean areItemStacksEqual(ItemStack a, ItemStack b) {
        return a == null && b == null || a != null && b != null && a.isItemStackEqual(b);
    }

    public static boolean areItemStackTagsEqual(ItemStack a, ItemStack b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        if (!mcc$sameVariant(a, b)) return false;
        CompoundTag tx = a.mcc$visibleData();
        CompoundTag ty = b.mcc$visibleData();
        if (tx != null && tx.contains(LEGACY_META_KEY)) tx = a.getTagCompound().mcc$modern();
        if (ty != null && ty.contains(LEGACY_META_KEY)) ty = b.getTagCompound().mcc$modern();
        return tx == null ? ty == null || ty.isEmpty() : tx.equals(ty) || tx.isEmpty() && ty == null;
    }

    /**
     * Whether two stacks of the same item and metadata may merge: a deepslate ore reads as the ore's own item to legacy code (recipes
     * accept it), but it must not stack onto the stone one, which would turn it into that. Asked wherever stacks are compared for
     * merging, with the tags.
     */
    public static boolean mcc$sameVariant(ItemStack a, ItemStack b) {
        var x = a.mcc$stack.getItem();
        var y = b.mcc$stack.getItem();
        return x == y || a.mcc$stack.isEmpty() || b.mcc$stack.isEmpty() || mcc$deepslateOre(x) == mcc$deepslateOre(y)
                || a.mcc$item != b.mcc$item || a.getItemDamage() != b.getItemDamage()
                || dev.modding.legacyconnector.core.flatten.RecipeCallers.matching();
    }

    private static boolean mcc$deepslateOre(net.minecraft.world.item.Item item) {
        return item instanceof dev.modding.legacyconnector.v1_7_10.adapter.TwinOreItem1710
                || dev.modding.legacyconnector.core.flatten.VanillaFlattening.stoneOreItem(item) != null;
    }

    public boolean canItemHarvestBlock(Block block) {
        return mcc$item != null && mcc$item.canHarvestBlock(block, this);
    }

    @Override
    public String toString() {
        return mcc$count() + "x" + (mcc$item == null ? "null" : mcc$item.getUnlocalizedName()) + "@" + getItemDamage();
    }

    public boolean hasEffect(int pass) {
        return mcc$item != null && mcc$item.hasEffect(this, pass);
    }

    /** 1.4.7: the damage the stack deals to the entity (the item's attack damage modifiers, added up). */
    public int getDamageVsEntity(legacyconnector.v1_7_10.net.minecraft.entity.Entity entity) {
        int damage = 0;
        for (Object modifier : getAttributeModifiers().get(legacyconnector.v1_7_10.net.minecraft.entity.SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName())) {
            if (modifier instanceof legacyconnector.v1_7_10.net.minecraft.entity.ai.attributes.AttributeModifier m && m.getOperation() == 0) damage += (int) m.getAmount();
        }
        return damage;
    }

    public com.google.common.collect.Multimap getAttributeModifiers() {
        return mcc$item == null ? com.google.common.collect.HashMultimap.create() : mcc$item.getAttributeModifiers(this);
    }

    public legacyconnector.v1_7_10.net.minecraft.util.IChatComponent func_151000_E() {
        return new legacyconnector.v1_7_10.net.minecraft.util.ChatComponentText(getDisplayName());
    }

    public void onBlockDestroyed(legacyconnector.v1_7_10.net.minecraft.world.World world, legacyconnector.v1_7_10.net.minecraft.block.Block block, int x, int y, int z,
            legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer player) {
        if (mcc$item != null) mcc$item.onBlockDestroyed(this, world, block, x, y, z, player);
    }

    /** {@code field_82843_f}: the frame this stack is shown in (legacy frames that have no modern entity). */
    private legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame itemFrame;

    /** Whether the stack is shown in an item frame (map renderers draw a framed map differently). */
    public boolean isOnItemFrame() {
        return itemFrame != null || mcc$stack.isFramed();
    }

    /** Records the frame the stack is shown in (the modern stack's entity representation when the frame is a real entity). */
    public void setItemFrame(legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame frame) {
        this.itemFrame = frame;
        if (frame == null) {
            if (mcc$stack.isFramed()) mcc$stack.setEntityRepresentation(null);
        } else if (frame.mcc$entity instanceof net.minecraft.world.entity.decoration.ItemFrame modern) {
            mcc$stack.setEntityRepresentation(modern);
        }
    }

    public legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame getItemFrame() {
        if (itemFrame != null) return itemFrame;
        var frame = mcc$stack.getFrame();
        return frame == null ? null : dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge.wrap(frame) instanceof legacyconnector.v1_7_10.net.minecraft.entity.item.EntityItemFrame f ? f : null;
    }
}
