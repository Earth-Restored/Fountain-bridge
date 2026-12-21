package micheal65536.fountain.utils.entities;

import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataType;
import org.jetbrains.annotations.NotNull;

public class SkeletonWolfJavaEntityInstance<T extends SkeletonWolfBedrockEntityInstance> extends AgeableJavaEntityInstance<T> {
	public SkeletonWolfJavaEntityInstance(@NotNull String bedrockEntityIdentifier, @NotNull T bedrockEntityInstance) {
		super(bedrockEntityIdentifier, bedrockEntityInstance);
	}

	@Override
	protected void onMetadataFieldChanged(@NotNull EntityMetadata<?, ? extends MetadataType<?>> metadata) {
		super.onMetadataFieldChanged(metadata);
		getMetadataField(metadata, 21, MetadataType.INT, value -> {
			this.bedrockEntityInstance.angry = value > 0;
		});
	}
}
