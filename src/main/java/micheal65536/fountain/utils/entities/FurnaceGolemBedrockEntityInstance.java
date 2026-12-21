package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class FurnaceGolemBedrockEntityInstance extends MobBedrockEntityInstance {
	public boolean angry = false;

	@Override
	protected void getEntityData(@NotNull Map<EntityDataType<?>, ?> entityData) {
		super.getEntityData(entityData);
		// MCE Furnace Golem render controller checks query.has_target to light up aggro_head & aggro_flames
		putEntityData(entityData, EntityDataTypes.TARGET_EID, this.angry ? 1L : 0L);
	}
}
