package dev.letsgoaway.geyserextras.core.parity.java.blockdisplay;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.imaginary.Quaternionf;
import org.geysermc.geyser.api.util.Identifier;
import org.geysermc.geyser.entity.BedrockEntityDefinition;
import org.geysermc.geyser.entity.EntityTypeBase;
import org.geysermc.geyser.entity.GeyserEntityType;
import org.geysermc.geyser.entity.VanillaEntityType;
import org.geysermc.geyser.entity.factory.EntityFactory;
import org.geysermc.geyser.entity.type.Entity;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataTypes;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.type.IntEntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.type.EntityType;
import org.geysermc.geyser.entity.spawn.EntitySpawnContext;
import org.geysermc.geyser.entity.type.living.animal.FoxEntity;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;

import java.util.function.BiConsumer;

public class BlockDisplayBaseEntity extends FoxEntity {

    private Vector3f baseTranslation = Vector3f.ZERO;
    private Vector3f blockDisplayScale = Vector3f.ONE;

    private Quaternionf leftRotation = Quaternionf.from(0, 0, 0, 1);
    private Quaternionf rightRotation = Quaternionf.from(0, 0, 0, 1);

    public BlockDisplayBaseEntity(EntitySpawnContext context) {
        super(context);
    }

    static <T extends BlockDisplayBaseEntity> VanillaEntityType<T> displayDefinition(
            Class<T> entityClass, EntityFactory<T> factory, BiConsumer<T, IntEntityMetadata> setBlock) {
        EntityTypeBase<Entity> entityBase = EntityTypeBase.baseBuilder(Entity.class)
                .addTranslator(MetadataTypes.BYTE, Entity::setFlags)
                .addTranslator(MetadataTypes.INT, Entity::setAir) // Air/bubbles
                .addTranslator(MetadataTypes.OPTIONAL_COMPONENT, Entity::setCustomName)
                .addTranslator(MetadataTypes.BOOLEAN, Entity::setCustomNameVisible)
                .addTranslator(MetadataTypes.BOOLEAN, Entity::setSilent)
                .addTranslator(MetadataTypes.BOOLEAN, Entity::setGravity)
                .addTranslator(MetadataTypes.POSE, (entity, entityMetadata) -> entity.setPose(entityMetadata.getValue()))
                .addTranslator(MetadataTypes.INT, Entity::setFreezing)
                .build();

        EntityTypeBase<BlockDisplayBaseEntity> displayBase = EntityTypeBase.baseInherited(BlockDisplayBaseEntity.class, entityBase)
                .addTranslator(null) // Interpolation delay
                .addTranslator(null) // Transformation interpolation duration
                .addTranslator(null) // Position/Rotation interpolation duration
                .addTranslator(MetadataTypes.VECTOR3, BlockDisplayBaseEntity::setTranslation) // Translation
                .addTranslator(MetadataTypes.VECTOR3, BlockDisplayBaseEntity::setScale) // Scale
                .addTranslator(MetadataTypes.QUATERNION, BlockDisplayBaseEntity::setLeftRotation) // Left rotation
                .addTranslator(MetadataTypes.QUATERNION, BlockDisplayBaseEntity::setRightRotation) // Right rotation
                .addTranslator(null) // Billboard render constraints
                .addTranslator(null) // Brightness override
                .addTranslator(null) // View range
                .addTranslator(null) // Shadow radius
                .addTranslator(null) // Shadow strength
                .addTranslator(null) // Width
                .addTranslator(null) // Height
                .addTranslator(null) // Glow color override
                .build();

        EntityTypeBase<T> display = EntityTypeBase.baseInherited(entityClass, displayBase)
                .addTranslator(MetadataTypes.BLOCK_STATE, setBlock)
                .build();
        // Geyser 2.13's VanillaEntityType.Builder always registers the result. Its registry
        // is already frozen here, so JavaAddEntityInjector supplies this definition directly.
        return new VanillaEntityType<>(factory, GeyserEntityType.ofVanilla(EntityType.BLOCK_DISPLAY),
                display.width(), display.height(), display.offset(),
                BedrockEntityDefinition.getVanilla(Identifier.of("minecraft:fox")), display.translators());
    }

    public Vector3f getTranslation() {
        return baseTranslation;
    }

    public void setTranslation(EntityMetadata<Vector3f, ?> translationMeta) {
        if (translationMeta.getValue() == null) {
            return;
        }
        this.baseTranslation = translationMeta.getValue();
    }

    public Vector3f getDisplayScale() {
        return this.blockDisplayScale;
    }

    public void setScale(EntityMetadata<Vector3f, ?> translationMeta) {
        if (translationMeta.getValue() == null) {
            return;
        }
        this.blockDisplayScale = translationMeta.getValue();
    }

    public Quaternionf getLeftRotation() {
        return this.leftRotation;
    }

    public void setLeftRotation(EntityMetadata<Quaternionf, ?> translationMeta) {
        if (translationMeta.getValue() == null) {
            this.leftRotation = Quaternionf.from(0, 0, 0, 1);
            return;
        }
        this.leftRotation = translationMeta.getValue();
    }

    public Quaternionf getRightRotation() {
        return this.rightRotation;
    }

    public void setRightRotation(EntityMetadata<Quaternionf, ?> translationMeta) {
        if (translationMeta.getValue() == null) {
            this.rightRotation = Quaternionf.from(0, 0, 0, 1);
            return;
        }
        this.rightRotation = translationMeta.getValue();
    }

}
