package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.entity.EntityFlag;
import org.jetbrains.annotations.NotNull;

import java.util.Set;

public class SkeletonWolfBedrockEntityInstance extends AgeableBedrockEntityInstance {
	public boolean angry = false;

	@Override
	protected void getEntityFlags(@NotNull Set<EntityFlag> entityFlags) {
		super.getEntityFlags(entityFlags);
		if (this.angry) {
			entityFlags.add(EntityFlag.ANGRY);
		}
	}
}
