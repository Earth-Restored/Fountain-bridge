package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class MuddyPigBedrockEntityInstance extends PigBedrockEntityInstance {
	public boolean muddy = false;

	@Override
	protected void getEntityData(@NotNull Map<EntityDataType<?>, ?> entityData) {
		super.getEntityData(entityData);
		putEntityData(entityData, EntityDataTypes.GENOA_ENTITY_DATA, (byte) (this.muddy ? 1 : 0));
	}
}
