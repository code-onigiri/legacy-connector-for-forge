package legacyconnector.v1_12_2.mezz.jei.transfer;

import java.util.List;

/** JEI 4's transfer error with a tooltip: the modern JEI shows the message on the plus button ({@code Jei1122Transfer.modern}). */
public class RecipeTransferErrorTooltip implements legacyconnector.v1_12_2.mezz.jei.api.recipe.transfer.IRecipeTransferError {
    private final List<String> message;

    public RecipeTransferErrorTooltip(String message) {
        this.message = List.of(message == null ? "" : message);
    }

    @Override
    public Type getType() {
        return Type.USER_FACING;
    }

    /** The message, one line per entry. */
    public List<String> mcc$message() {
        return message;
    }
}
