package micheal65536.fountain.utils.entities;

import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataType;
import org.jetbrains.annotations.NotNull;

public class BoulderingZombieJavaEntityInstance<T extends BoulderingZombieBedrockEntityInstance> extends ZombieJavaEntityInstance<T> {
	public BoulderingZombieJavaEntityInstance(@NotNull String bedrockEntityIdentifier, @NotNull T bedrockEntityInstance) {
		super(bedrockEntityIdentifier, bedrockEntityInstance);
	}

	@Override
	protected void onMetadataFieldChanged(@NotNull EntityMetadata<?, ? extends MetadataType<?>> metadata) {
		super.onMetadataFieldChanged(metadata);
		getMetadataField(metadata, 19, MetadataType.BOOLEAN, value -> {
			this.bedrockEntityInstance.climbing = value;
		});
	}
}
