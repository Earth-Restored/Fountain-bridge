package micheal65536.fountain.preview;

import org.apache.logging.log4j.LogManager;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import micheal65536.fountain.utils.entities.PersonaMobBedrockEntityInstance;

import java.util.HashMap;
import java.util.List;
import java.util.Set;

class PreviewEntityConverter {
	private static final Set<String> SUPPORTED_VANILLA_ENTITIES = Set.of(
			"minecraft:chicken",
			"minecraft:cow",
			"minecraft:pig",
			"minecraft:sheep",
			"minecraft:rabbit",
			"minecraft:ocelot",
			"minecraft:parrot",
			"minecraft:polar_bear",
			"minecraft:squid",
			"minecraft:salmon",
			"minecraft:creeper",
			"minecraft:skeleton",
			"minecraft:spider",
			"minecraft:zombie",
			"minecraft:witch",
			"minecraft:slime",
			"minecraft:wolf",
			"minecraft:llama",
			"minecraft:iron_golem",
			"minecraft:snow_golem",
			"minecraft:minecart"
	);

	private static final Set<String> SKIPPED_GENOA_ENTITIES = Set.of(
			"genoa:melon_seed_projectile",
			"genoa:bone_shard",
			"genoa:rotten_flesh_projectile"
	);

	@Nullable
	public static PreviewModel.Entity convert(@NotNull NbtMap entityTag) {
		String javaId = entityTag.getString("id", "");
		if (javaId.isEmpty()) {
			return null;
		}

		String bedrockName = mapJavaIdToBedrock(javaId);
		if (bedrockName == null) {
			LogManager.getLogger().debug("Skipping unsupported entity {} in buildplate preview", javaId);
			return null;
		}

		List<Double> posList = entityTag.getList("Pos", NbtType.DOUBLE);
		if (posList == null || posList.size() < 3) {
			return null;
		}
		float x = posList.get(0).floatValue();
		float y = posList.get(1).floatValue();
		float z = posList.get(2).floatValue();

		float yaw = 0.0f;
		float pitch = 0.0f;
		List<Float> rotList = entityTag.getList("Rotation", NbtType.FLOAT);
		if (rotList != null && rotList.size() >= 2) {
			yaw = rotList.get(0);
			pitch = rotList.get(1);
		}

		PreviewModel.Entity.Position position = new PreviewModel.Entity.Position(x, y, z);
		// MCE PreviewModel.Entity.Rotation is (x = pitch, y = yaw), whereas Java NBT Rotation is [yaw, pitch].
		// Keep x (pitch) at 0 so mobs looking up/down stay upright in the static preview.
		PreviewModel.Entity.Rotation rotation = new PreviewModel.Entity.Rotation(0.0f, yaw);
		float shadowSize = getShadowSize(bedrockName);

		HashMap<String, Object> extraData = new HashMap<>();

		if (entityTag.containsKey("Age", NbtType.INT) && entityTag.getInt("Age") < 0) {
			extraData.put("is_baby", true);
		} else if (entityTag.getBoolean("IsBaby", false)) {
			extraData.put("is_baby", true);
		}

		if (entityTag.getBoolean("Sheared", false)) {
			extraData.put("is_sheared", true);
		}

		int changeColor = -1;
		if (bedrockName.equals("minecraft:sheep") && entityTag.containsKey("Color", NbtType.BYTE)) {
			int color = entityTag.getByte("Color") & 0xFF;
			extraData.put("color", color);
			changeColor = getSheepDyeColorArgb(color);
		}

		if ((bedrockName.equals("minecraft:parrot") || bedrockName.equals("minecraft:llama")) && entityTag.containsKey("Variant", NbtType.INT)) {
			extraData.put("variant", entityTag.getInt("Variant"));
		} else if (bedrockName.equals("minecraft:rabbit") && entityTag.containsKey("RabbitType", NbtType.INT)) {
			extraData.put("variant", entityTag.getInt("RabbitType"));
		}

		if ((bedrockName.equals("minecraft:slime") || bedrockName.startsWith("genoa:genoa_slime")) && entityTag.containsKey("Size", NbtType.INT)) {
			extraData.put("slime_size", entityTag.getInt("Size"));
		}

		if (bedrockName.equals("genoa:mud_pig")) {
			boolean dried = entityTag.getBoolean("Dried", false);
			extraData.put("is_muddy", !dried);
		}

		String skinData = "";
		boolean isPersonaSkin = false;
		if (bedrockName.equals("minecraft:persona_mob")) {
			String personaAppearance = entityTag.getString("PersonaAppearance", "");
			String personaSkinId = entityTag.getString("PersonaSkinId", "");
			if (!personaAppearance.isEmpty()) {
				skinData = personaAppearance;
				isPersonaSkin = true;
			} else if (!personaSkinId.isEmpty()) {
				skinData = personaSkinId;
				isPersonaSkin = false;
			} else {
				skinData = PersonaMobBedrockEntityInstance.DEFAULT_SKIN_DATA;
				isPersonaSkin = true;
			}
		}

		return new PreviewModel.Entity(
				bedrockName,
				position,
				rotation,
				position,
				shadowSize,
				0,
				changeColor,
				-1,
				extraData.isEmpty() ? null : extraData,
				skinData,
				isPersonaSkin
		);
	}

	@Nullable
	private static String mapJavaIdToBedrock(@NotNull String javaId) {
		if (javaId.equals("fountain:persona_mob")) {
			return "minecraft:persona_mob";
		}
		if (javaId.equals("minecraft:glow_squid")) {
			return "genoa:glow_squid";
		}
		if (javaId.equals("minecraft:tropical_fish")) {
			return "minecraft:tropicalfish";
		}
		if (javaId.startsWith("genoa:")) {
			return SKIPPED_GENOA_ENTITIES.contains(javaId) ? null : javaId;
		}
		if (SUPPORTED_VANILLA_ENTITIES.contains(javaId)) {
			return javaId;
		}
		return null;
	}

	private static float getShadowSize(@NotNull String bedrockName) {
		if (bedrockName.endsWith("_chicken") || bedrockName.equals("minecraft:chicken")
				|| bedrockName.endsWith("_rabbit") || bedrockName.equals("minecraft:rabbit")
				|| bedrockName.equals("minecraft:parrot") || bedrockName.equals("minecraft:salmon")
				|| bedrockName.equals("minecraft:tropicalfish")) {
			return 0.3f;
		}
		if (bedrockName.endsWith("_cow") || bedrockName.equals("minecraft:cow")
				|| bedrockName.equals("genoa:moo_bloom") || bedrockName.equals("genoa:moolip")
				|| bedrockName.equals("genoa:furnace_golem") || bedrockName.equals("minecraft:iron_golem")
				|| bedrockName.equals("genoa:jolly_llama") || bedrockName.equals("minecraft:llama")
				|| bedrockName.equals("minecraft:polar_bear") || bedrockName.equals("minecraft:spider")) {
			return 0.7f;
		}
		return 0.5f;
	}

	private static int getSheepDyeColorArgb(int color) {
		return switch (color) {
		case 0 -> 0xFFF9FFFE;  // white
		case 1 -> 0xFFF9801D;  // orange
		case 2 -> 0xFFC74EBD;  // magenta
		case 3 -> 0xFF3AB3DA;  // light_blue
		case 4 -> 0xFFFED83D;  // yellow
		case 5 -> 0xFF80C71F;  // lime
		case 6 -> 0xFFF38BAA;  // pink
		case 7 -> 0xFF474F52;  // gray
		case 8 -> 0xFF9D9D97;  // light_gray
		case 9 -> 0xFF169C9C;  // cyan
		case 10 -> 0xFF8932B8; // purple
		case 11 -> 0xFF3C44AA; // blue
		case 12 -> 0xFF835432; // brown
		case 13 -> 0xFF5E7C16; // green
		case 14 -> 0xFFB02E26; // red
		case 15 -> 0xFF1D1D21; // black
		default -> -1;
		};
	}
}
