package legacyconnector.v1_12_2.net.minecraft.client.gui.achievement;

import java.util.LinkedList;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiButton;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiOptionButton;
import legacyconnector.v1_12_2.net.minecraft.client.gui.GuiScreen;
import legacyconnector.v1_12_2.net.minecraft.client.gui.IProgressMeter;
import legacyconnector.v1_12_2.net.minecraft.client.gui.MccParented;
import legacyconnector.v1_12_2.net.minecraft.client.resources.I18n;
import legacyconnector.v1_12_2.net.minecraft.stats.Achievement;
import legacyconnector.v1_12_2.net.minecraft.stats.StatisticsManager;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_12_2.net.minecraftforge.common.AchievementPage;

/**
 * The achievement map of 1.8 to 1.11. The achievements of those mods are advancements here, so displaying it shows the advancements screen; a mod's own
 * subclass runs its {@code initGui} first and is replaced on its first tick. The fields stand in 1.8's order: mods set the page by field index (20).
 */
public class GuiAchievements extends GuiScreen implements IProgressMeter, MccParented {
    protected static int field_146572_y;
    protected static int field_146571_z;
    protected static int field_146559_A;
    protected static int field_146560_B;
    protected static ResourceLocation field_146561_C = new ResourceLocation("textures/gui/achievement/achievement_background.png");
    protected GuiScreen parentScreen;
    protected int field_146555_f = 256;
    protected int field_146557_g = 202;
    protected int field_146563_h;
    protected int field_146564_i;
    protected float field_146570_r = 1.0F;
    protected double field_146569_s;
    protected double field_146568_t;
    protected double field_146567_u;
    protected double field_146566_v;
    protected double field_146565_w;
    protected double field_146573_x;
    protected int field_146554_D;
    protected StatisticsManager statFileWriter;
    protected boolean loadingAchievements;
    private int currentPage = -1;
    private GuiButton button;
    private final LinkedList<Achievement> minecraftAchievements = new LinkedList<>();

    public GuiAchievements(GuiScreen parent, StatisticsManager stats) {
        this.parentScreen = parent;
        this.statFileWriter = stats;
    }

    @Override
    public GuiScreen mcc$parent() {
        return parentScreen;
    }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiOptionButton(1, width / 2 + 24, height / 2 + 74, 80, 20, I18n.format("gui.done")));
        buttonList.add(button = new GuiButton(2, (width - field_146555_f) / 2 + 24, height / 2 + 74, 125, 20, AchievementPage.getTitle(currentPage)));
    }

    @Override
    public void updateScreen() {
        // only a mod's subclass is ever hosted: the plain screen is replaced when it is displayed
        if (getClass() == GuiAchievements.class) return;
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null && currentPage >= 0 && currentPage < AchievementPage.getAchievementPages().size()) {
            var advancements = player.connection.getAdvancements();
            var tab = advancements.getAdvancements().get(dev.modding.legacyconnector.v1_7_10.bridge.Achievements1710.pageRoot(AchievementPage.getTitle(currentPage)));
            if (tab != null) advancements.setSelectedTab(tab, true);
        }
        mc.displayGuiScreen(new GuiAchievements(parentScreen, statFileWriter));
    }

    @Override
    public void onStatsUpdated() {
        loadingAchievements = false;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return !loadingAchievements;
    }
}
