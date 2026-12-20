package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IEntityStyle;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;

public class ElementEntity extends BaseElement {
    private final String entityName;
    private final Entity entity;
    private final IEntityStyle style;

    public ElementEntity(String entityName, IEntityStyle style) {
        this.entityName = entityName;
        this.entity = null;
        this.style = style;
    }

    public ElementEntity(Entity entity, IEntityStyle style) {
        this.entityName = null;
        this.entity = entity;
        this.style = style;
    }

    public String getEntityName() {
        return entityName;
    }

    public Entity getEntity() {
        return entity;
    }

    public IEntityStyle getStyle() {
        return style;
    }

    @Override
    public int getID() {
        return 5;
    }
}
