package micheal65536.fountain.utils.entities;

import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataType;
import org.jetbrains.annotations.NotNull;

public class PersonaMobJavaEntityInstance<T extends PersonaMobBedrockEntityInstance> extends MobJavaEntityInstance<T> {
	public PersonaMobJavaEntityInstance(@NotNull String bedrockEntityIdentifier, @NotNull T bedrockEntityInstance) {
		super(bedrockEntityIdentifier, bedrockEntityInstance);
	}

	@Override
	protected void onAdded() {
		this.bedrockEntityInstance.javaEntityId = this.getInstanceId();
		super.onAdded();
	}

	@Override
	protected void onMetadataFieldChanged(@NotNull EntityMetadata<?, ? extends MetadataType<?>> metadata) {
		super.onMetadataFieldChanged(metadata);
		getMetadataField(metadata, 16, MetadataType.STRING, value -> {
			this.bedrockEntityInstance.skinId = value != null ? value : "";
		});
		getMetadataField(metadata, 17, MetadataType.STRING, value -> {
			this.bedrockEntityInstance.skinData = value != null ? value : "";
		});
		getMetadataField(metadata, 18, MetadataType.STRING, value -> {
			this.bedrockEntityInstance.ownerPlayfabId = value != null ? value : "";
		});
	}
}
