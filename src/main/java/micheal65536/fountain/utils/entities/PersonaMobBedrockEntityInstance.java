package micheal65536.fountain.utils.entities;

import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataType;
import org.cloudburstmc.protocol.bedrock.data.entity.EntityDataTypes;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class PersonaMobBedrockEntityInstance extends MobBedrockEntityInstance {
	public static final String DEFAULT_SKIN_ID = "c18e65aa-7b21-4637-9b63-8ad63622ef01_Steve";
	public static final String DEFAULT_SKIN_DATA = "[{\"arm\":\"\",\"skcol\":\"#0\",\"skin\":true},{\"id\":\"c18e65aa-7b21-4637-9b63-8ad63622ef01_Steve\"}]";

	public int javaEntityId = -1;
	@NotNull
	public String skinId = DEFAULT_SKIN_ID;
	@NotNull
	public String skinData = DEFAULT_SKIN_DATA;
	@NotNull
	public String ownerPlayfabId = "";

	@Override
	protected void getEntityData(@NotNull Map<EntityDataType<?>, ?> entityData) {
		super.getEntityData(entityData);
		// ID 105 (STRING) = PersonaAppearance JSON (always set)
		// ID 41  (STRING) = classic PersonaSkinId (set when PersonaAppearance is empty)
		// ID 104 (STRING) = OwnerPlayfabId
		putEntityData(entityData, EntityDataTypes.GENOA_PERSONA_APPEARANCE, this.skinData);
		if (this.skinData.isEmpty() && !this.skinId.isEmpty()) {
			putEntityData(entityData, EntityDataTypes.ACTIONS, this.skinId);
		}
		if (!this.ownerPlayfabId.isEmpty()) {
			putEntityData(entityData, EntityDataTypes.GENOA_OWNER_PLAYFAB_ID, this.ownerPlayfabId);
		}
	}
}
