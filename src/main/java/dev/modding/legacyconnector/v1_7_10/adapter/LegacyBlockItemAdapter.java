package dev.modding.legacyconnector.v1_7_10.adapter;

import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.BlockItem;

/**
 * Modern block item for one metadata variant of a 1.7.10 {@code ItemBlock}. Placement runs the legacy ItemBlock
 * code (which calls {@code onBlockPlaced}/{@code onBlockPlacedBy} and decrements the stack itself) instead of the
 * modern {@link BlockItem#place} logic.
 */
public class LegacyBlockItemAdapter extends BlockItem implements LegacyItemHolder {
    /** The legacy item and its overrides, replaced whole by {@link #rebind}. */
    private volatile LegacyItemBinding binding;
    private final int meta;

    /** The flattened subtype block this subtype places (see BlockFlattening1710), or null: the legacy block's base block. */
    private volatile LegacyBlockAdapter flattened;

    public LegacyBlockItemAdapter(LegacyBlockAdapter block, Item legacy, int meta, Properties properties) {
        super(block.block(), properties);
        this.binding = LegacyItemBinding.of(legacy);
        this.meta = meta;
    }

    /**
     * As after the 1.13 flattening, the block of a subtype item is the block whose default state is that subtype: modern code that
     * places {@code getBlock().defaultBlockState()} (display stands, framed and copycat blocks) gets the subtype, not metadata 0.
     * Placement by the player still runs the legacy ItemBlock code (see {@link #useOn}).
     */
    @Override
    public net.minecraft.world.level.block.Block getBlock() {
        LegacyBlockAdapter f = flattened;
        return f != null ? f.block() : super.getBlock();
    }

    /** Points this subtype at its flattened block (null: back to the base block); the caller updates {@code Item.BY_BLOCK}. */
    public void setFlattenedBlock(LegacyBlockAdapter block) {
        this.flattened = block;
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(dev.modding.legacyconnector.v1_7_10.client.Client1710.ITEM_EXTENSIONS);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return ItemCallbacks.useOn(binding.legacy(), context, false);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemCallbacks.use(binding.legacy(), level, player, hand);
    }

    @Override
    public boolean doesSneakBypassUse(ItemStack stack, net.minecraft.world.level.LevelReader level, BlockPos pos, Player player) {
        return ItemCallbacks.sneakBypass(binding.legacy(), level, pos, player) || super.doesSneakBypassUse(stack, level, pos, player);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return ItemCallbacks.useOn(binding.legacy(), context, true);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        return ItemCallbacks.finishUsing(binding.legacy(), stack, level, entity);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return ItemCallbacks.useDuration(binding.legacy(), stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return ItemCallbacks.useAnimation(binding.legacy(), stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        ItemCallbacks.useTick(binding.legacy(), stack, level, entity, remainingUseDuration);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        ItemCallbacks.releaseUsing(binding.legacy(), stack, level, entity, timeLeft);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        ItemCallbacks.inventoryTick(binding.legacy(), stack, level, entity, slot, selected);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        return ItemCallbacks.hurtEnemy(binding.legacy(), stack, target, attacker);
    }

    public float getAttackDamageBonus(net.minecraft.world.entity.Entity target, float damage, net.minecraft.world.damagesource.DamageSource source) {
        return Math.max(-damage, ItemCallbacks.attackDamageBonus(binding.legacy(), target, source));
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        return ItemCallbacks.mineBlock(binding.legacy(), stack, level, state, pos, miner);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return ItemCallbacks.interactLiving(binding.legacy(), stack, player, target);
    }

    @Override
    public void appendHoverText(ItemStack stack, @javax.annotation.Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ItemCallbacks.tooltip(binding.legacy(), stack, tooltip, flag);
    }

    /** 1.7.10 re-equipped the held item only for another item or damage value; a stack whose NBT changes while held (a charged sword) stays up. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return ItemCallbacks.reequip(oldStack, newStack, slotChanged);
    }

    @Override
    public Component getName(ItemStack stack) {
        return ItemCallbacks.rarityName(binding.legacy(), stack, ItemCallbacks.name(binding.legacy(), stack, binding.customName()), binding.customRarity());
    }

    @Override
    public String getDescriptionId() {
        return binding.legacy().getUnlocalizedName() + ".name";
    }

    /** The stack's key as 1.7.10's getItemStackDisplayName looked it up (getUnlocalizedNameInefficiently: a subtype's own key), so native code translating the stack finds the mod's text. */
    @Override
    public String getDescriptionId(ItemStack stack) {
        try {
            var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
            String name = view == null ? null : binding.legacy().getUnlocalizedNameInefficiently(view);
            if (name != null && !name.isEmpty()) return name + ".name";
        } catch (RuntimeException | LinkageError e) {
            // the stack-free key below, as before
        }
        return getDescriptionId();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        var view = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
        return view != null && binding.legacy().hasEffect(view, 0); // 1.7.10 RenderItem asked the pass form; its default asks hasEffect(stack)
    }

    /** An ItemBlock draws a bar too (energy cells and tanks showing their charge through Forge's showDurabilityBar). */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return ItemCallbacks.barVisible(binding.legacy(), stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return ItemCallbacks.barWidth(binding.legacy(), stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return ItemCallbacks.barColor(binding.legacy(), stack);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        return ItemCallbacks.destroySpeed(binding.legacy(), stack, state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return ItemCallbacks.correctTool(binding.legacy(), stack, state) || super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        return ItemCallbacks.remainder(binding.legacy(), stack);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return ItemCallbacks.hasRemainder(binding.legacy(), stack);
    }

    @Override
    public int getBurnTime(ItemStack stack, RecipeType<?> recipeType) {
        int t = ItemCallbacks.burnTime(stack);
        if (t <= 0) t = super.getBurnTime(stack, recipeType);
        return t > 0 ? t : ItemCallbacks.woodBurnTime(binding.legacy());
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        return ItemCallbacks.entityItemUpdate(binding.legacy(), entity);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        return ItemCallbacks.leftClickEntity(binding.legacy(), stack, player, target);
    }

    /** Stack size and durability as the item holds them now. */
    @Override
    public int getMaxStackSize(ItemStack stack) {
        int limit = binding.legacy().getItemStackLimit();
        return limit > 0 ? limit : super.getMaxStackSize(stack);
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        int dmg = binding.legacy().getMaxDamage();
        return dmg > 0 ? dmg : super.getMaxDamage(stack);
    }

    /** Runs {@code replacement} from now on (a registry or id-table swap of the legacy item); the modern item and its stacks stay. */
    public void rebind(Item replacement) {
        binding = LegacyItemBinding.of(replacement);
    }

    @Override
    public Object legacyItem() {
        return binding.legacy();
    }

    @Override
    public int legacyMeta() {
        return meta;
    }
}
