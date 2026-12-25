package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class RemotePlayerBedrockEntityInstance extends LivingBedrockEntityInstance {
	public final UUID playerUuid;
	public final String username;
	public final String xuid;
	public final SerializedSkin skin;

	public RemotePlayerBedrockEntityInstance(
			@NotNull UUID playerUuid,
			@NotNull String username,
			@NotNull String xuid,
			@NotNull SerializedSkin skin) {
		this.playerUuid = playerUuid;
		this.username = username;
		this.xuid = xuid;
		this.skin = skin;
	}
}
