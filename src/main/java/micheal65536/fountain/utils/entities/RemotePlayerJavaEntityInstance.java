package micheal65536.fountain.utils.entities;

import org.jetbrains.annotations.NotNull;

public class RemotePlayerJavaEntityInstance extends LivingJavaEntityInstance<RemotePlayerBedrockEntityInstance> {
	public RemotePlayerJavaEntityInstance(@NotNull RemotePlayerBedrockEntityInstance bedrockEntityInstance) {
		super("minecraft:player", bedrockEntityInstance);
	}

	@Override
	protected void onAdded() {
		this.bedrockEntityInstance.setPos(this.getPos());
		this.bedrockEntityInstance.setVelocity(this.getVelocity());
		this.bedrockEntityInstance.setOnGround(this.getOnGround());
		this.bedrockEntityInstance.setYaw(this.getYaw());
		this.bedrockEntityInstance.setPitch(this.getPitch());
		this.bedrockEntityInstance.setHeadYaw(this.getHeadYaw());
		this.addBedrockPlayerEntity(this.bedrockEntityInstance);
	}
}
