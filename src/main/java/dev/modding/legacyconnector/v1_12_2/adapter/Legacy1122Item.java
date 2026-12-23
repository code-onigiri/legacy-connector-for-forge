package dev.modding.legacyconnector.v1_12_2.adapter;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The modern item for one metadata variant of a 1.12.2 item. */
public class Legacy1122Item extends net.minecraft.world.item.Item implements dev.modding.legacyconnector.util.HeldStackSwap.Hosted {
    /** Volatile: a registry override rebinds it ({@link #mcc$rebind}). */
    private volatile Item legacy;
    private final int meta;

    public Legacy1122Item(Item legacy, int meta, Properties properties) {
        super(properties);
        this.legacy = legacy;
        this.meta = meta;
    }

    public Item legacy() {
        return legacy;
    }

    /** A registry override (1.12's ForgeRegistry) put another legacy item where this one's was: this modern item now runs it. */
    public void mcc$rebind(Item replacement) {
        this.legacy = replacement;
        this.callbacks = null;
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(dev.modding.legacyconnector.v1_12_2.client.Client1122.ITEM_EXTENSIONS);
    }

    public int meta() {
        return meta;
    }

    @Override
    public String getDescriptionId() {
        return legacy.getUnlocalizedName() + ".name";
    }

    /**
     * The stack's key as 1.12's getItemStackDisplayName looked it up: getUnlocalizedNameInefficiently (a subtype's own key, an
     * ItemBlock that names itself after its block's namespaced key), so vanilla and native code translating the stack find the mod's text.
     */
    @Override
    public String getDescriptionId(ItemStack stack) {
        String key = stackKey(legacy, stack);
        return key != null ? key : getDescriptionId();
    }

    /** The key 1.12 named a stack of {@code legacy} by ({@code getUnlocalizedNameInefficiently} + ".name"), or null when it gives none. */
    static String stackKey(legacyconnector.v1_12_2.net.minecraft.item.Item legacy, ItemStack stack) {
        try {
            var legacyStack = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.view(stack);
            String name = legacyStack == null || legacyStack.isEmpty() ? null : legacy.getUnlocalizedNameInefficiently(legacyStack);
            return name == null || name.isEmpty() ? null : name + ".name";
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        Component name = ItemNames1122.name(legacy, stack, meta);
        return name != null ? name : super.getName(stack);
    }

    @Override
    public net.minecraft.world.food.FoodProperties getFoodProperties(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return LegacyFood1122.properties(legacy, stack);
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        return cb().use ? cb().use(context) : super.useOn(context);
    }

    // ------------------------------------------------------------------ hooks the legacy item overrides (see ItemCallbacks1122)

    private volatile ItemCallbacks1122 callbacks;

    private ItemCallbacks1122 cb() {
        var c = callbacks;
        if (c == null) callbacks = c = new ItemCallbacks1122(legacy);
        return c;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand) {
        return cb().rightClick ? cb().rightClick(level, player, hand) : super.use(level, player, hand);
    }

    @Override
    public net.minecraft.world.InteractionResult onItemUseFirst(ItemStack stack, net.minecraft.world.item.context.UseOnContext context) {
        return cb().useFirst ? cb().useFirst(context) : super.onItemUseFirst(stack, context);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (cb().update) cb().update(stack, level, entity, slot, selected);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity) {
        if (cb().useFinish) return cb().useFinish(stack, level, entity);
        ItemStack eaten = cb().foodEaten ? stack.copy() : null;
        ItemStack out = super.finishUsingItem(stack, level, entity);
        if (eaten != null) cb().foodEaten(eaten, level, entity);
        return out;
    }

    @Override
    public void releaseUsing(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity, int timeLeft) {
        if (cb().stoppedUsing) cb().stoppedUsing(stack, level, entity, timeLeft);
        else super.releaseUsing(stack, level, entity, timeLeft);
    }

    @Override
    public void onUseTick(net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity, ItemStack stack, int remaining) {
        if (cb().usingTick) cb().usingTick(stack, entity, remaining);
        else super.onUseTick(level, entity, stack, remaining);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        int modern = super.getUseDuration(stack);
        return cb().useDuration ? cb().useDuration(stack, modern) : modern;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        var modern = super.getUseAnimation(stack);
        return cb().useAction ? cb().useAction(stack, modern) : modern;
    }

    /**
     * Shields: 1.12 blocked while an item with the BLOCK use action was raised (Forge's isShield for the shield item); the modern game asks
     * for the shield-block ability, so legacy shields block and wear like vanilla's.
     */
    @Override
    public boolean canPerformAction(ItemStack stack, net.minecraftforge.common.ToolAction itemAbility) {
        if (itemAbility == net.minecraftforge.common.ToolActions.SHIELD_BLOCK) {
            try {
                var view = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
                if (legacy.isShield(view, null) || legacy.getItemUseAction(view) == legacyconnector.v1_12_2.net.minecraft.item.EnumAction.BLOCK) return true;
            } catch (RuntimeException | LinkageError e) {
                // not a shield
            }
        }
        // fishing rods: the modern hook keeps fishing while its owner holds an item that can cast
        if (itemAbility == net.minecraftforge.common.ToolActions.FISHING_ROD_CAST && legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemFishingRod) {
            return true;
        }
        // legacy tools as modern tools: the shim's tool classes or a declared Forge tool class answer the matching abilities
        String toolClass = toolClassOf(itemAbility);
        if (toolClass != null && hasToolClass(toolClass, stack)) return true;
        return super.canPerformAction(stack, itemAbility);
    }

    private static String toolClassOf(net.minecraftforge.common.ToolAction a) {
        if (a == net.minecraftforge.common.ToolActions.PICKAXE_DIG) return "pickaxe";
        if (a == net.minecraftforge.common.ToolActions.AXE_DIG || a == net.minecraftforge.common.ToolActions.AXE_STRIP
                || a == net.minecraftforge.common.ToolActions.AXE_SCRAPE || a == net.minecraftforge.common.ToolActions.AXE_WAX_OFF) return "axe";
        if (a == net.minecraftforge.common.ToolActions.SHOVEL_DIG || a == net.minecraftforge.common.ToolActions.SHOVEL_FLATTEN) return "shovel";
        if (a == net.minecraftforge.common.ToolActions.HOE_DIG || a == net.minecraftforge.common.ToolActions.HOE_TILL) return "hoe";
        if (a == net.minecraftforge.common.ToolActions.SWORD_DIG) return "sword";
        if (a == net.minecraftforge.common.ToolActions.SHEARS_DIG || a == net.minecraftforge.common.ToolActions.SHEARS_HARVEST) return "shears";
        return null;
    }

    private boolean hasToolClass(String toolClass, ItemStack stack) {
        switch (toolClass) {
            case "pickaxe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemPickaxe) return true; break;
            case "axe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemAxe) return true; break;
            case "shovel": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSpade) return true; break;
            case "hoe": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemHoe) return true; break;
            case "sword": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemSword) return true; break;
            case "shears": if (legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemShears) return true; break;
            default: break;
        }
        try {
            var classes = legacy.getToolClasses(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack));
            return classes != null && classes.contains(toolClass);
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    /**
     * The armor slot of the item: Forge's getEquipmentSlot(stack), else an ItemArmor's armorType. The modern game puts only items that
     * name their slot into armor slots (by hand, dispenser or /item), so legacy chestplates, leggings and boots could not be worn.
     */
    @Override
    public net.minecraft.world.entity.EquipmentSlot getEquipmentSlot(ItemStack stack) {
        try {
            var view = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
            var slot = legacy.getEquipmentSlot(view);
            if (slot == null && legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemArmor armor) slot = armor.armorType;
            if (slot != null) {
                return switch (slot) {
                    case MAINHAND -> net.minecraft.world.entity.EquipmentSlot.MAINHAND;
                    case OFFHAND -> net.minecraft.world.entity.EquipmentSlot.OFFHAND;
                    case FEET -> net.minecraft.world.entity.EquipmentSlot.FEET;
                    case LEGS -> net.minecraft.world.entity.EquipmentSlot.LEGS;
                    case CHEST -> net.minecraft.world.entity.EquipmentSlot.CHEST;
                    case HEAD -> net.minecraft.world.entity.EquipmentSlot.HEAD;
                };
            }
        } catch (RuntimeException | LinkageError e) {
            // no slot of its own
        }
        return super.getEquipmentSlot(stack);
    }

    /** 1.12's armor slots asked {@code Item.isValidArmor(stack, slot, entity)}: an item without an armor slot of its own may be worn, an armor piece may refuse. */
    @Override
    public boolean canEquip(ItemStack stack, net.minecraft.world.entity.EquipmentSlot armorType, net.minecraft.world.entity.Entity entity) {
        legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot slot = switch (armorType) {
            case HEAD -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.HEAD;
            case CHEST -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.CHEST;
            case LEGS -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.LEGS;
            case FEET -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.FEET;
            default -> null;
        };
        if (slot == null) return super.canEquip(stack, armorType, entity);
        try {
            return legacy.isValidArmor(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack), slot,
                    entity == null ? null : dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122.wrap(entity));
        } catch (RuntimeException | LinkageError e) {
            return super.canEquip(stack, armorType, entity);
        }
    }

    /**
     * The item's attribute modifiers per slot (armor points and toughness of armor, attack damage and speed of weapons, mods' own
     * modifiers) from the legacy getAttributeModifiers(slot, stack). Without this every legacy armor gave 0 armor and every weapon
     * hit like a fist.
     */
    @Override
    public com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> getAttributeModifiers(
            net.minecraft.world.entity.EquipmentSlot slot, ItemStack stack) {
        var base = super.getAttributeModifiers(slot, stack);
        try {
            var view = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
            var legacySlot = switch (slot) {
                case MAINHAND -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.MAINHAND;
                case OFFHAND -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.OFFHAND;
                case FEET -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.FEET;
                case LEGS -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.LEGS;
                case CHEST -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.CHEST;
                case HEAD -> legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot.HEAD;
            };
            var map = legacy.getAttributeModifiers(legacySlot, view);
            if (map == null || map.isEmpty()) return base;
            com.google.common.collect.ImmutableMultimap.Builder<net.minecraft.world.entity.ai.attributes.Attribute, net.minecraft.world.entity.ai.attributes.AttributeModifier> builder =
                    com.google.common.collect.ImmutableMultimap.builder();
            boolean any = false;
            for (var e : map.entries()) {
                var attribute = legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.IAttribute.mcc$modernByName(e.getKey());
                if (attribute == null || e.getValue() == null) continue;
                builder.put(attribute.value(), e.getValue().mcc$modern());
                any = true;
            }
            return any ? builder.build() : base;
        } catch (RuntimeException | LinkageError e) {
            return base;
        }
    }

    /** The enchanting table's enchantability: the legacy getItemEnchantability (tool and armor materials, mods' overrides), 0 without it. */
    @Override
    public int getEnchantmentValue(ItemStack stack) {
        try {
            return Math.max(0, legacy.getItemEnchantability(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack)));
        } catch (RuntimeException | LinkageError e) {
            return super.getEnchantmentValue(stack);
        }
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, net.minecraft.world.entity.LivingEntity target, net.minecraft.world.entity.LivingEntity attacker) {
        return cb().hit ? cb().hit(stack, target, attacker) : super.hurtEnemy(stack, target, attacker);
    }

    /** Forge's Item.onBlockStartBreak (NeoForge has no such hook; EventBridge1122 calls it from the break event): true cancels the break. */
    public boolean mcc$blockStartBreak(ItemStack stack, net.minecraft.core.BlockPos pos, net.minecraft.world.entity.player.Player player) {
        return cb().startBreak && cb().blockStartBreak(stack, pos, player);
    }

    /** Elytra flight for a chest item a legacy library's interface says glides ({@link dev.modding.legacyconnector.v1_12_2.bridge.ElytraProviders1122}). */
    @Override
    public boolean canElytraFly(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return glides(stack, entity, false);
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, net.minecraft.world.entity.LivingEntity entity, int flightTicks) {
        return glides(stack, entity, false);
    }

    private boolean glides(ItemStack stack, net.minecraft.world.entity.LivingEntity entity, boolean stopping) {
        if (!dev.modding.legacyconnector.v1_12_2.bridge.ElytraProviders1122.any()) return false;
        try {
            Boolean r = dev.modding.legacyconnector.v1_12_2.bridge.ElytraProviders1122.flying(legacy,
                    dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.view(stack), ItemCallbacks1122.living(entity), stopping);
            return r != null && r;
        } finally {
            dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.flushViews();
        }
    }

    /** Forge's Item.onEntitySwing: true cancels the swing. */
    @Override
    public boolean onEntitySwing(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return cb().swing && cb().entitySwing(stack, entity);
    }

    /** Whether the hook is asked about every replaced stack (it may carry client state over), see HeldStackSwap. */
    @Override
    public boolean legacyconnector$ownReequipHook() {
        return cb().reequip;
    }

    /** Forge's Item.shouldCauseReequipAnimation: whether a changed stack in hand lowers and raises the held item. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return cb().reequip ? cb().reequip(oldStack, newStack, slotChanged) : super.shouldCauseReequipAnimation(oldStack, newStack, slotChanged);
    }

    /**
     * Forge's Item.shouldCauseBlockBreakReset: whether a held stack that changed while mining starts the block over. Without it any tag change
     * did: tools that write their tag on every swing (Thermal's drill and saw mark themselves active) never broke a block.
     */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return cb().breakReset ? cb().breakReset(oldStack, newStack) : super.shouldCauseBlockBreakReset(oldStack, newStack);
    }

    /** Forge's Item.canContinueUsing: whether a held stack that changed while being used goes on being used. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return cb().continueUsing ? cb().continueUsing(oldStack, newStack) : super.canContinueUsing(oldStack, newStack);
    }

    @Override
    public boolean mineBlock(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.core.BlockPos pos, net.minecraft.world.entity.LivingEntity entity) {
        return cb().destroyed ? cb().destroyed(stack, level, state, pos, entity) : super.mineBlock(stack, level, state, pos, entity);
    }

    /** Set while the legacy item answers a mining query: a mod's getDestroySpeed asking ForgeHooks.isToolEffective comes back here. */
    private static final ThreadLocal<Boolean> MINING_QUERY = new ThreadLocal<>();

    /**
     * Mining speed: the legacy getDestroySpeed of items that override it and of every legacy tool (ItemTool's Forge rules: the tool
     * classes' blocks at the material's efficiency). Legacy items have no modern Tool component, so tools mined at hand speed.
     */
    @Override
    public float getDestroySpeed(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        float modern = super.getDestroySpeed(stack, state);
        if (!(cb().destroySpeed || legacy instanceof legacyconnector.v1_12_2.net.minecraft.item.ItemTool) || MINING_QUERY.get() != null) return modern;
        MINING_QUERY.set(Boolean.TRUE);
        try {
            return cb().destroySpeed(stack, state, modern);
        } finally {
            MINING_QUERY.remove();
        }
    }

    /** Drops of blocks that need the right tool (stone, ores): Forge 1.12's harvest rules on the legacy item (see ItemCallbacks1122.correctTool). */
    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, net.minecraft.world.level.block.state.BlockState state) {
        if (MINING_QUERY.get() == null) {
            MINING_QUERY.set(Boolean.TRUE);
            try {
                if (cb().correctTool(stack, state)) return true;
            } finally {
                MINING_QUERY.remove();
            }
        }
        return super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.LivingEntity target, net.minecraft.world.InteractionHand hand) {
        return cb().interact ? cb().interact(stack, player, target, hand) : super.interactLivingEntity(stack, player, target, hand);
    }

    @Override
    public net.minecraft.network.chat.Component getHighlightTip(ItemStack stack, net.minecraft.network.chat.Component displayName) {
        return cb().highlightTip ? cb().highlightTip(stack, displayName) : super.getHighlightTip(stack, displayName);
    }

    /** The legacy item's own font for this stack (Forge's getFontRenderer), or null for the game's. */
    public legacyconnector.v1_12_2.net.minecraft.client.gui.FontRenderer mcc$fontRenderer(ItemStack stack) {
        return cb().fontRenderer ? cb().fontRenderer(stack) : null;
    }

    @Override
    public String getCreatorModId(ItemStack stack) {
        String id = cb().creatorModId ? cb().creatorModId(stack) : null;
        return id != null ? id : super.getCreatorModId(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        boolean modern = super.isFoil(stack);
        return cb().effect ? cb().effect(stack, modern) : modern;
    }

    /** Reading a stack-dependent maximum converts the stack, which reads its damage: nested reads answer the component's value. */
    private static final ThreadLocal<Boolean> READING_MAX = new ThreadLocal<>();

    private boolean stackDurability() {
        return dev.modding.legacyconnector.v1_12_2.bridge.ItemBridge1122.stackDurability(legacy);
    }

    /** A stack-dependent maximum ({@code Item.getMaxDamage(ItemStack)} of the legacy item): Tinkers' tools read theirs from their stats. */
    @Override
    public int getMaxDamage(ItemStack stack) {
        if (legacy == null || READING_MAX.get() != null) return super.getMaxDamage(stack);
        READING_MAX.set(Boolean.TRUE);
        try {
            if (!stackDurability()) {
                int max = legacy.getMaxDamage();
                return max > 0 && legacy.isDamageable() ? max + 1 : 0;
            }
            return Math.max(0, legacy.getMaxDamage(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack)));
        } catch (RuntimeException | LinkageError e) {
            return super.getMaxDamage(stack);
        } finally {
            READING_MAX.remove();
        }
    }

    /** With a stack-dependent maximum the damage is kept as the legacy item set it: 1.12 stored it as it was, the legacy item clamps it itself. */
    @Override
    public int getDamage(ItemStack stack) {
        if (!stackDurability()) return super.getDamage(stack);
        return stack.hasTag() ? Math.max(0, stack.getTag().getInt("Damage")) : 0;
    }

    @Override
    public void setDamage(ItemStack stack, int damage) {
        if (!stackDurability()) {
            super.setDamage(stack, damage);
            return;
        }
        if (damage > 0) stack.getOrCreateTag().putInt("Damage", damage);
        else stack.removeTagKey("Damage");
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        Boolean legacyBar = cb().durabilityBar ? cb().durabilityBar(stack) : null;
        return legacyBar != null ? legacyBar : super.isBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Integer w = cb().durability ? cb().barWidth(stack) : null;
        return w != null ? Math.max(0, Math.min(13, w)) : super.getBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        Integer c = cb().durabilityColor ? cb().barColor(stack) : null;
        return c != null ? c : super.getBarColor(stack);
    }

    /** 1.12 container items (Forge, stack-aware): the tool that loses durability, the item that is never used up, the bucket left over. */
    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return cb().hasRemainder(stack);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return cb().remainder(stack);
    }

    @Override
    public void onCraftedBy(ItemStack stack, net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player) {
        super.onCraftedBy(stack, level, player);
        if (cb().created) cb().created(stack, level, player);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, @javax.annotation.Nullable net.minecraft.world.level.Level level,
            java.util.List<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        if (cb().tooltip) cb().appendHoverText(stack, level, lines, flag);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
        return cb().entityItemUpdate ? cb().entityItemUpdate(entity) : super.onEntityItemUpdate(stack, entity);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player) {
        return cb().sneakBypass ? cb().sneakBypass(stack, level, pos, player) : super.doesSneakBypassUse(stack, level, pos, player);
    }

    @Override
    public boolean canAttackBlock(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.entity.player.Player player) {
        if (cb().creativeDestroy && player.isCreative() && !cb().creativeDestroy(player.getMainHandItem(), level, pos, player)) return false;
        return super.canAttackBlock(state, level, pos, player);
    }

    /** Furnace fuel: the item's own getItemBurnTime when it gives one (0 = not fuel), else the usual rules (fuel data maps, fuel handlers). */
    @Override
    public int getBurnTime(ItemStack stack, net.minecraft.world.item.crafting.RecipeType<?> recipeType) {
        if (cb().burn) {
            int t = cb().burnTime(stack);
            if (t >= 0) return t;
        }
        int t = super.getBurnTime(stack, recipeType);
        return t > 0 ? t : cb().classBurnTime();
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return cb().bookEnchant ? cb().bookEnchantable(stack, book) : super.isBookEnchantable(stack, book);
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return super.isRepairable(stack) && cb().combinable();
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repairCandidate) {
        return cb().repair ? cb().repairable(stack, repairCandidate) : super.isValidRepairItem(stack, repairCandidate);
    }

    @Override
    public boolean canDisableShield(ItemStack stack, ItemStack shield, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.entity.LivingEntity attacker) {
        return cb().disablesShield(stack, shield, entity, attacker);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity) {
        return cb().leftClick ? cb().leftClickEntity(stack, player, entity) : super.onLeftClickEntity(stack, player, entity);
    }

    @Override
    public boolean onDroppedByPlayer(ItemStack stack, net.minecraft.world.entity.player.Player player) {
        return cb().dropped ? cb().droppedByPlayer(stack, player) : super.onDroppedByPlayer(stack, player);
    }

    /** The enchanting table offers an enchantment as the item's canApplyAtEnchantingTable says, when the mod answers it itself. */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, net.minecraft.world.item.enchantment.Enchantment enchantment) {
        if (cb().enchantTable) {
            Boolean r = cb().enchantingTable(stack, net.minecraft.core.Holder.direct(enchantment));
            if (r != null) return r;
        }
        return super.canApplyAtEnchantingTable(stack, enchantment);
    }
}
