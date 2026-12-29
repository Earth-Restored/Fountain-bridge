package micheal65536.fountain.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.LoginPacket;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.Locale;
import java.util.UUID;

public class LoginUtils {
	private static final String DEFAULT_SKIN_RESOURCE_PATCH = "{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}";

	@Nullable
	public static LoginInfo getLoginInfo(@NotNull LoginPacket loginPacket) {
		String uuid = null;
		String username = null;
		String xuid = "";
		String joinCode = "";
		SerializedSkin skin = createDefaultSkin();

		String extra = loginPacket.getExtra();

		String[] parts = extra.split("\\.");
		if (parts.length < 2) {
			return null;
		}
		String dataBase64 = parts[1];

		String data;
		try {
			data = new String(Base64.getUrlDecoder().decode(dataBase64), StandardCharsets.UTF_8);
		} catch (IllegalArgumentException exception) {
			return null;
		}

		try {
			JsonObject obj = JsonParser.parseReader(new StringReader(data)).getAsJsonObject();

			uuid = obj.get("PlatformOnlineId").getAsString().toLowerCase(Locale.ROOT);
			username = obj.get("ThirdPartyName").getAsString();
			if (obj.has("GenoaConnectionData") && obj.get("GenoaConnectionData").isJsonObject()) {
				JsonObject genoaConnectionData = obj.getAsJsonObject("GenoaConnectionData");
				joinCode = getStringOr(genoaConnectionData, "session_id", "");
			}
			skin = parseSkin(obj);
		} catch (JsonParseException | UnsupportedOperationException | IllegalStateException | NullPointerException exception) {
			return null;
		}

		if (uuid == null || username == null) {
			return null;
		}

		try {
			for (String chainEntry : loginPacket.getChain()) {
				String[] cParts = chainEntry.split("\\.");
				if (cParts.length < 2) {
					continue;
				}
				String cJson = new String(Base64.getUrlDecoder().decode(cParts[1]), StandardCharsets.UTF_8);
				JsonObject cObj = JsonParser.parseReader(new StringReader(cJson)).getAsJsonObject();
				if (cObj.has("extraData") && cObj.get("extraData").isJsonObject()) {
					JsonObject extraData = cObj.getAsJsonObject("extraData");
					if (extraData.has("XUID") && !extraData.get("XUID").isJsonNull()) {
						xuid = extraData.get("XUID").getAsString();
						break;
					}
				}
			}
		} catch (Exception ignored) {
			// keep empty xuid
		}

		return new LoginInfo(uuid, username, xuid, joinCode, skin);
	}

	@NotNull
	public static SerializedSkin createDefaultSkin() {
		byte[] pixels = new byte[64 * 64 * 4];
		for (int i = 0; i < pixels.length; i += 4) {
			pixels[i] = (byte) 0x7A;
			pixels[i + 1] = (byte) 0xA8;
			pixels[i + 2] = (byte) 0xD8;
			pixels[i + 3] = (byte) 0xFF;
		}
		return SerializedSkin.of(
				"Standard_Custom_" + UUID.randomUUID(),
				"",
				DEFAULT_SKIN_RESOURCE_PATCH,
				ImageData.of(64, 64, pixels),
				Collections.emptyList(),
				ImageData.EMPTY,
				"",
				"",
				false,
				false,
				false,
				"",
				"Standard_Custom");
	}

	@NotNull
	private static SerializedSkin parseSkin(@NotNull JsonObject obj) {
		try {
			String skinId = getStringOr(obj, "SkinId", "Standard_Custom_" + UUID.randomUUID());
			String playFabId = getStringOr(obj, "PlayFabId", "");
			String skinResourcePatch = decodeBase64String(getStringOr(obj, "SkinResourcePatch", ""), DEFAULT_SKIN_RESOURCE_PATCH);
			String skinDataB64 = getStringOr(obj, "SkinData", "");
			int skinWidth = getIntOr(obj, "SkinImageWidth", 64);
			int skinHeight = getIntOr(obj, "SkinImageHeight", 64);
			if (skinDataB64.isEmpty()) {
				return createDefaultSkin();
			}
			byte[] skinBytes = Base64.getDecoder().decode(skinDataB64);
			ImageData skinImage = ImageData.of(skinWidth, skinHeight, skinBytes);

			String capeId = getStringOr(obj, "CapeId", "");
			String capeDataB64 = getStringOr(obj, "CapeData", "");
			ImageData capeImage = ImageData.EMPTY;
			if (!capeDataB64.isEmpty()) {
				int capeWidth = getIntOr(obj, "CapeImageWidth", 64);
				int capeHeight = getIntOr(obj, "CapeImageHeight", 32);
				capeImage = ImageData.of(capeWidth, capeHeight, Base64.getDecoder().decode(capeDataB64));
			}

			String geometryData = decodeBase64String(getStringOr(obj, "SkinGeometryData", ""), "");
			String animationData = decodeBase64String(getStringOr(obj, "SkinAnimationData", ""), "");
			boolean premium = getBoolOr(obj, "PremiumSkin", false);
			boolean persona = getBoolOr(obj, "PersonaSkin", false);
			boolean capeOnClassic = getBoolOr(obj, "CapeOnClassicSkin", false);
			String armSize = getStringOr(obj, "ArmSize", "wide");
			String skinColor = getStringOr(obj, "SkinColor", "#0");

			return SerializedSkin.of(
					skinId,
					playFabId,
					skinResourcePatch,
					skinImage,
					Collections.emptyList(),
					capeImage,
					geometryData,
					animationData,
					premium,
					persona,
					capeOnClassic,
					capeId,
					skinId,
					armSize,
					skinColor,
					Collections.emptyList(),
					Collections.emptyList());
		} catch (Exception ignored) {
			return createDefaultSkin();
		}
	}

	private static String getStringOr(JsonObject obj, String key, String fallback) {
		JsonElement el = obj.get(key);
		return el != null && !el.isJsonNull() ? el.getAsString() : fallback;
	}

	private static int getIntOr(JsonObject obj, String key, int fallback) {
		JsonElement el = obj.get(key);
		return el != null && !el.isJsonNull() ? el.getAsInt() : fallback;
	}

	private static boolean getBoolOr(JsonObject obj, String key, boolean fallback) {
		JsonElement el = obj.get(key);
		return el != null && !el.isJsonNull() ? el.getAsBoolean() : fallback;
	}

	private static String decodeBase64String(String b64, String fallback) {
		if (b64 == null || b64.isEmpty()) {
			return fallback;
		}
		try {
			return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}

	public static final class LoginInfo {
		@NotNull
		public final String uuid;
		@NotNull
		public final String username;
		@NotNull
		public final String xuid;
		@NotNull
		public final String joinCode;
		@NotNull
		public final SerializedSkin skin;

		private LoginInfo(@NotNull String uuid, @NotNull String username, @NotNull String xuid, @NotNull String joinCode, @NotNull SerializedSkin skin) {
			this.uuid = uuid;
			this.username = username;
			this.xuid = xuid;
			this.joinCode = joinCode;
			this.skin = skin;
		}
	}
}
