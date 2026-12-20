package dev.modding.legacyconnector.compat.kubejs;

import java.util.List;

/**
 * A value of the translated-ZenScript runtime that answers members itself (items, ore entries, liquids, data, the globals). Each method
 * returns {@link Z#NONE} for a member it does not have; {@link Z} then reports it as unresolved.
 */
interface ZenObject {
    /** The ZenScript type name, for reports and {@code instanceof} ({@code IItemStack}, {@code IOreDictEntry}, ...). */
    String typeName();

    /** {@code x instanceof t} for a type other than {@link #typeName} (a super type: an {@code IPlayer} is an {@code IEntityLivingBase}). */
    default boolean zinstance(String type) {
        return false;
    }

    default Object zget(Z z, String name) {
        return Z.NONE;
    }

    default Object zcall(Z z, String name, List<Object> args) {
        return Z.NONE;
    }

    /** {@code this op other}; {@link Z#NONE} when the operator does not apply. */
    default Object zop(Z z, String op, Object other) {
        return Z.NONE;
    }

    /** {@code left op this}, asked when the left operand did not answer. */
    default Object zopRight(Z z, String op, Object left) {
        return Z.NONE;
    }

    default boolean zset(Z z, String name, Object value) {
        return false;
    }

    /** {@code this[key]}: by default the member of that name. */
    default Object zindex(Z z, Object key) {
        return zget(z, String.valueOf(key));
    }

    /** A value that can be called directly ({@code print("x")}). */
    interface Callable {
        Object zinvoke(Z z, List<Object> args);
    }
}
