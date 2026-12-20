package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

public class ElementText extends BaseElement {
    private final String text;

    public ElementText(String text) {
        this.text = text == null ? "" : text;
    }

    public String getText() {
        return text;
    }

    @Override
    public int getID() {
        return 1;
    }
}
