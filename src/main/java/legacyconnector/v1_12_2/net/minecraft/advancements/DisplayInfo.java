package legacyconnector.v1_12_2.net.minecraft.advancements;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraft.util.text.ITextComponent;

/** How an advancement shows: title, description, icon, frame, tab background, position in the tree and visibility. */
public class DisplayInfo {
    private final ITextComponent title;
    private final ITextComponent description;
    private final ItemStack icon;
    private final ResourceLocation background;
    private final FrameType frame;
    private final boolean showToast;
    private final boolean announceToChat;
    private final boolean hidden;
    private float x;
    private float y;

    public DisplayInfo(ItemStack icon, ITextComponent title, ITextComponent description, ResourceLocation background, FrameType frame, boolean showToast,
            boolean announceToChat, boolean hidden) {
        this.title = title;
        this.description = description;
        this.icon = icon;
        this.background = background;
        this.frame = frame;
        this.showToast = showToast;
        this.announceToChat = announceToChat;
        this.hidden = hidden;
    }

    /** The legacy view of the game's display info (not a 1.12 method). */
    public static DisplayInfo mcc$of(net.minecraft.advancements.DisplayInfo d) {
        if (d == null) return null;
        var bg = d.getBackground();
        DisplayInfo out = new DisplayInfo(dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(d.getIcon()),
                text(d.getTitle()), text(d.getDescription()), bg == null ? null : new ResourceLocation(bg.getNamespace(), bg.getPath()),
                FrameType.mcc$of(d.getFrame()), d.shouldShowToast(), d.shouldAnnounceChat(), d.isHidden());
        out.setPosition(d.getX(), d.getY());
        return out;
    }

    private static ITextComponent text(net.minecraft.network.chat.Component c) {
        return new legacyconnector.v1_12_2.net.minecraft.util.text.TextComponentString(c == null ? "" : c.getString());
    }

    /** 1.12's network form: title, description, icon, frame, flags (background, toast, hidden), the background, x and y. */
    public void write(legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer buf) {
        buf.writeTextComponent(title);
        buf.writeTextComponent(description);
        buf.writeItemStack(icon);
        buf.writeEnumValue(frame);
        int flags = 0;
        if (background != null) flags |= 1;
        if (showToast) flags |= 2;
        if (hidden) flags |= 4;
        buf.writeInt(flags);
        if (background != null) buf.writeResourceLocation(background);
        buf.writeFloat(x);
        buf.writeFloat(y);
    }

    /** Reads {@link #write}'s form (the client does not announce to chat, as in 1.12). */
    public static DisplayInfo read(legacyconnector.v1_12_2.net.minecraft.network.PacketBuffer buf) throws java.io.IOException {
        ITextComponent title = buf.readTextComponent();
        ITextComponent description = buf.readTextComponent();
        ItemStack icon = buf.readItemStack();
        FrameType frame = buf.readEnumValue(FrameType.class);
        int flags = buf.readInt();
        ResourceLocation background = (flags & 1) != 0 ? buf.readResourceLocation() : null;
        DisplayInfo out = new DisplayInfo(icon, title, description, background, frame, (flags & 2) != 0, false, (flags & 4) != 0);
        out.setPosition(buf.readFloat(), buf.readFloat());
        return out;
    }

    public void setPosition(float x, float y) {
        this.x = x;
        this.y = y;
    }

    public ITextComponent getTitle() {
        return title;
    }

    public ITextComponent getDescription() {
        return description;
    }

    public ItemStack getIcon() {
        return icon;
    }

    public ResourceLocation getBackground() {
        return background;
    }

    public FrameType getFrame() {
        return frame;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }

    public boolean shouldShowToast() {
        return showToast;
    }

    public boolean shouldAnnounceToChat() {
        return announceToChat;
    }

    public boolean isHidden() {
        return hidden;
    }
}
