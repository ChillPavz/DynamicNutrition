package com.chillpavz.dynamicnutrition.config;

import java.util.ArrayList;
import java.util.List;

import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

import com.chillpavz.dynamicnutrition.Constants;

/**
 * The cloth-config data class, one copy for every loader.
 *
 * <p>It is compiled per loader rather than in common because {@code common} cannot see cloth at all,
 * and it holds no logic: {@link ClothCompat} copies every value into {@link NutritionConfig}, which
 * is the only thing the rest of the mod reads.
 *
 * <p><b>Nothing outside {@link ClothCompat} may name this class.</b> It implements a cloth
 * interface, so merely loading it needs cloth on the classpath, and cloth is optional.
 *
 * <p>The {@code Category} annotations are the tabs of the config screen and nothing else: the saved
 * file stays flat, so a file written before the tabs existed loads unchanged.
 */
@Config(name = Constants.MOD_ID)
public class ClothConfigData implements ConfigData {

    // ---------------------------------------------------------------- HUD

    // First row of the first tab: it governs the screen itself, so it should be the easiest to find.
    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    public boolean configTooltips = true;

    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    public boolean hudEnabled = true;

    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -120, max = 120)
    public int hudOffsetX = 0;

    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -80, max = 40)
    public int hudOffsetY = 0;

    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    public boolean announceStatusChanges = true;

    @ConfigEntry.Category("hud")
    @ConfigEntry.Gui.Tooltip
    public boolean mealPreviewEnabled = true;

    // ---------------------------------------------------------------- inventory

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    public boolean finderTooltipsEnabled = true;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    public boolean browserUnvaluedFoods = false;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    public boolean effectHoverEnabled = true;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    public boolean buttonEnabled = true;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -160, max = 4)
    public int buttonOffsetX = 0;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -4, max = 150)
    public int buttonOffsetY = 0;

    @ConfigEntry.Category("inventory")
    @ConfigEntry.Gui.Tooltip
    public boolean tooltipEnabled = true;

    // ---------------------------------------------------------------- variety

    @ConfigEntry.Category("variety")
    @ConfigEntry.Gui.Tooltip
    public boolean varietyEnabled = true;

    @ConfigEntry.Category("variety")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int varietyWindow = 8;

    @ConfigEntry.Category("variety")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 100)
    public int varietyPenaltyPercent = 20;

    @ConfigEntry.Category("variety")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 100)
    public int varietyFloorPercent = 30;

    // ---------------------------------------------------------------- effects

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    public boolean effectsEnabled = true;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    public boolean showEffectsOnHud = true;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    public boolean showEffectsInInventory = true;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int speedPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int slownessPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int strengthPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int weaknessPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int resistancePercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int hungerPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int regenerationPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int blindnessPercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int hastePercent = 50;

    @ConfigEntry.Category("effects")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int miningFatiguePercent = 50;

    // ---------------------------------------------------------------- attributes

    // The extra attributes of each effect. Their own tab since the lists made Effects hard to read;
    // declared after effects so the tab sits right after it. The saved file is flat, so moving a
    // field between tabs changes nothing on disk.

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> speedExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> slownessExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> strengthExtra = new ArrayList<>(NutritionConfig.DEFAULT_STRENGTH_EXTRA);

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> weaknessExtra = new ArrayList<>(NutritionConfig.DEFAULT_WEAKNESS_EXTRA);

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> resistanceExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> hungerExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> regenerationExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> blindnessExtra = new ArrayList<>();

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> hasteExtra = new ArrayList<>(NutritionConfig.DEFAULT_HASTE_EXTRA);

    @ConfigEntry.Category("attributes")
    @ConfigEntry.Gui.Tooltip
    public List<String> miningFatigueExtra = new ArrayList<>(NutritionConfig.DEFAULT_MINING_FATIGUE_EXTRA);

    // ---------------------------------------------------------------- hunger

    @ConfigEntry.Category("hunger")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 200)
    public int hungerDrainPercent = 100;

    @ConfigEntry.Category("hunger")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int satietyPercent = 100;

    @ConfigEntry.Category("hunger")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int activityDecayPercent = 100;

    @ConfigEntry.Category("hunger")
    @ConfigEntry.Gui.Tooltip
    public boolean ketosisEnabled = true;
}
