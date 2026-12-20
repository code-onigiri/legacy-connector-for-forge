package dev.modding.legacyconnector.compat.kubejs;

import java.util.ArrayList;
import java.util.List;

/**
 * A liquid stack ({@code <liquid:water> * 1000}, {@code ILiquidStack}), with the data tag {@code withTag} gave it (null for none). As a
 * crafting ingredient it is any container holding that liquid ({@code legacyconnector:script}); {@code mods.*} handlers take it as is.
 */
record ZLiquid(String name, int amount, Object tag) implements ZenObject {
    ZLiquid(String name, int amount) {
        this(name, amount, null);
    }

    @Override
    public String typeName() {
        return "ILiquidStack";
    }

    @Override
    public Object zget(Z z, String member) {
        return switch (member) {
            case "name", "displayName", "commandString" -> member.equals("commandString") ? toString() : name;
            case "amount" -> amount;
            case "definition" -> new ZLiquid(name, 1);
            case "tag" -> tag == null ? null : ZData.of(tag);
            case "temperature" -> 300;
            case "density", "viscosity" -> 1000;
            case "luminosity" -> 0;
            case "gaseous", "isGaseous" -> false;
            case "items" -> new ArrayList<>();
            case "liquids" -> new ArrayList<>(List.of(this));
            default -> Z.NONE;
        };
    }

    @Override
    public Object zcall(Z z, String member, List<Object> args) {
        return switch (member) {
            case "withAmount", "amount" -> new ZLiquid(name, args.isEmpty() ? 1 : Z.toInt(args.get(0)), tag);
            case "withTag" -> new ZLiquid(name, amount, args.isEmpty() ? null : ZGlobals.plain(args.get(0)));
            // on every container holding the liquid (ZItem.tooltip), as CraftTweaker matched a liquid against the hovered stack
            case "addTooltip", "addShiftTooltip", "clearTooltip", "removeTooltip", "addAdvancedTooltip", "addShiftAdvancedTooltip" ->
                    ZItem.tooltip(z, "ILiquidStack", this, member, args);
            case "matches", "contains" -> !args.isEmpty() && args.get(0) instanceof ZLiquid l && l.name.equalsIgnoreCase(name);
            case "or" -> ZOr.of(this, args.isEmpty() ? null : args.get(0));
            case "marked", "reuse", "noReturn" -> this;
            default -> Z.NONE;
        };
    }

    @Override
    public Object zop(Z z, String op, Object other) {
        return switch (op) {
            case "*" -> Z.isNumber(other) ? new ZLiquid(name, Z.toInt(other), tag) : Z.NONE;
            case "|" -> ZOr.of(this, other);
            case "in", "has" -> other instanceof ZLiquid l && l.name.equalsIgnoreCase(name);
            default -> Z.NONE;
        };
    }

    @Override
    public String toString() {
        return "<liquid:" + name + ">" + (amount != 1 ? " * " + amount : "");
    }
}
