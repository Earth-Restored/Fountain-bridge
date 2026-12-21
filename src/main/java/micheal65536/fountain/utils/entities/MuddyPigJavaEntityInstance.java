package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.GenoaMolangVariable;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.EntityMetadata;
import org.geysermc.mcprotocollib.protocol.data.game.entity.metadata.MetadataType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class MuddyPigJavaEntityInstance<T extends MuddyPigBedrockEntityInstance> extends PigJavaEntityInstance<T> {
	public MuddyPigJavaEntityInstance(@NotNull String bedrockEntityIdentifier, @NotNull T bedrockEntityInstance) {
		super(bedrockEntityIdentifier, bedrockEntityInstance);
	}

	@Override
	protected void onMetadataFieldChanged(@NotNull EntityMetadata<?, ? extends MetadataType<?>> metadata) {
		super.onMetadataFieldChanged(metadata);
		// Index 19 is DRIED (true = dried, false = muddy)
		getMetadataField(metadata, 19, MetadataType.BOOLEAN, value -> {
			this.bedrockEntityInstance.muddy = !value;
		});
		// Index 20 is MUD_STATE (0=IDLE, 1=SEEK_MUD, 2=HOP_INTO_MUD, 3=ROLLING, 4=CELEBRATING)
		getMetadataField(metadata, 20, MetadataType.BYTE, state -> {
			this.bedrockEntityInstance.sendMolangVariables(List.of(
					new GenoaMolangVariable("variable.seek_mud", state == 1 ? 1.0f : 0.0f),
					new GenoaMolangVariable("variable.hop_into_mud", state == 2 ? 1.0f : 0.0f),
					new GenoaMolangVariable("variable.mud_rolling", state == 3 ? 1.0f : 0.0f),
					new GenoaMolangVariable("variable.celebrate_mud", state == 4 ? 1.0f : 0.0f)
			));
		});
	}
}
