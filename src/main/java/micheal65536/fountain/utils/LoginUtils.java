package micheal65536.fountain.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.LogManager;
import org.cloudburstmc.protocol.bedrock.data.skin.ImageData;
import org.cloudburstmc.protocol.bedrock.data.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.LoginPacket;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class LoginUtils {
	private static final String DEFAULT_SKIN_RESOURCE_PATCH = "{\"geometry\":{\"default\":\"geometry.humanoid.custom\"}}";

	@NotNull
	public static ECPublicKey parsePublicKey(@NotNull String base64Spki) throws GeneralSecurityException {
		return EncryptionUtils.parseKey(base64Spki);
	}

	@Nullable
	public static LoginInfo getLoginInfo(@NotNull LoginPacket loginPacket) {
		return getLoginInfo(loginPacket, null);
	}

	@Nullable
	public static LoginInfo getLoginInfo(@NotNull LoginPacket loginPacket, @Nullable ECPublicKey trustedAuthPublicKey) {
		if (trustedAuthPublicKey != null) {
			return getVerifiedLoginInfo(loginPacket, trustedAuthPublicKey);
		}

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

		return new LoginInfo(uuid, username, xuid, joinCode, skin, null);
	}

	@Nullable
	private static LoginInfo getVerifiedLoginInfo(@NotNull LoginPacket loginPacket, @NotNull ECPublicKey trustedAuthPublicKey) {
		List<String> chain = loginPacket.getChain();
		if (chain == null || chain.isEmpty()) {
			LogManager.getLogger().warn("Chain auth failed: empty chain");
			return null;
		}

		long nowSeconds = Instant.now().getEpochSecond();
		boolean rootTrusted = false;
		ECPublicKey expectedKey = null;
		String verifiedUuid = null;
		String verifiedUsername = null;
		String verifiedXuid = "";

		try {
			for (int index = 0; index < chain.size(); index++) {
				String chainEntry = chain.get(index);
				String[] parts = chainEntry.split("\\.");
				if (parts.length != 3) {
					LogManager.getLogger().warn("Chain auth failed: link {} has {} JWT parts", index, parts.length);
					return null;
				}

				JsonObject header = JsonParser.parseReader(new StringReader(new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8))).getAsJsonObject();
				JsonObject payload = JsonParser.parseReader(new StringReader(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8))).getAsJsonObject();

				if (!"ES384".equals(getStringOr(header, "alg", ""))) {
					LogManager.getLogger().warn("Chain auth failed: link {} unexpected alg '{}'", index, getStringOr(header, "alg", ""));
					return null;
				}

				String x5u = getStringOr(header, "x5u", "");
				if (x5u.isEmpty()) {
					LogManager.getLogger().warn("Chain auth failed: link {} missing x5u", index);
					return null;
				}
				ECPublicKey headerKey = parsePublicKey(x5u);

				if (expectedKey == null) {
					if (headerKey.equals(trustedAuthPublicKey)) {
						expectedKey = trustedAuthPublicKey;
						rootTrusted = true;
					} else {
						expectedKey = headerKey;
					}
				} else {
					if (!headerKey.equals(expectedKey)) {
						LogManager.getLogger().warn("Chain auth failed: link {} x5u does not match previous identityPublicKey", index);
						return null;
					}
					if (headerKey.equals(trustedAuthPublicKey)) {
						rootTrusted = true;
					}
				}

				if (!verifyEs384Signature(parts[0] + "." + parts[1], parts[2], expectedKey)) {
					LogManager.getLogger().warn("Chain auth failed: link {} invalid ES384 signature", index);
					return null;
				}

				if (payload.has("nbf") && !payload.get("nbf").isJsonNull() && nowSeconds + 60 < payload.get("nbf").getAsLong()) {
					LogManager.getLogger().warn("Chain auth failed: link {} not yet valid (nbf)", index);
					return null;
				}
				if (payload.has("exp") && !payload.get("exp").isJsonNull() && nowSeconds - 60 > payload.get("exp").getAsLong()) {
					LogManager.getLogger().warn("Chain auth failed: link {} expired (exp)", index);
					return null;
				}

				if (rootTrusted && payload.has("extraData") && payload.get("extraData").isJsonObject()) {
					JsonObject extraData = payload.getAsJsonObject("extraData");
					String identity = getStringOr(extraData, "identity", "");
					String displayName = getStringOr(extraData, "displayName", "");
					if (!identity.isEmpty()) {
						verifiedUuid = identity.toLowerCase(Locale.ROOT);
					}
					if (!displayName.isEmpty()) {
						verifiedUsername = displayName;
					}
					verifiedXuid = getStringOr(extraData, "XUID", "");
				}

				String nextKeyBase64 = getStringOr(payload, "identityPublicKey", "");
				if (!nextKeyBase64.isEmpty()) {
					expectedKey = parsePublicKey(nextKeyBase64);
				}
			}

			if (!rootTrusted || expectedKey == null || verifiedUuid == null || verifiedUsername == null) {
				LogManager.getLogger().warn("Chain auth failed: chainSize={} rootTrusted={} hasKey={} hasUuid={} hasUsername={}", chain.size(), rootTrusted, expectedKey != null, verifiedUuid != null, verifiedUsername != null);
				return null;
			}

			String extra = loginPacket.getExtra();
			String[] extraParts = extra.split("\\.");
			if (extraParts.length != 3) {
				LogManager.getLogger().warn("Chain auth failed: extra has {} JWT parts", extraParts.length);
				return null;
			}
			JsonObject extraHeader = JsonParser.parseReader(new StringReader(new String(Base64.getUrlDecoder().decode(extraParts[0]), StandardCharsets.UTF_8))).getAsJsonObject();
			if (!"ES384".equals(getStringOr(extraHeader, "alg", ""))) {
				LogManager.getLogger().warn("Chain auth failed: extra unexpected alg '{}'", getStringOr(extraHeader, "alg", ""));
				return null;
			}
			if (!verifyEs384Signature(extraParts[0] + "." + extraParts[1], extraParts[2], expectedKey)) {
				LogManager.getLogger().warn("Chain auth failed: extra invalid ES384 signature");
				return null;
			}

			JsonObject extraObj = JsonParser.parseReader(new StringReader(new String(Base64.getUrlDecoder().decode(extraParts[1]), StandardCharsets.UTF_8))).getAsJsonObject();
			String joinCode = "";
			if (extraObj.has("GenoaConnectionData") && extraObj.get("GenoaConnectionData").isJsonObject()) {
				joinCode = getStringOr(extraObj.getAsJsonObject("GenoaConnectionData"), "session_id", "");
			}
			SerializedSkin skin = parseSkin(extraObj);
			return new LoginInfo(verifiedUuid, verifiedUsername, verifiedXuid, joinCode, skin, expectedKey);
		} catch (Exception exception) {
			LogManager.getLogger().warn("Chain auth failed with exception", exception);
			return null;
		}
	}

	private static boolean verifyEs384Signature(@NotNull String signingInput, @NotNull String signatureBase64Url, @NotNull ECPublicKey publicKey) {
		try {
			byte[] signatureBytes = Base64.getUrlDecoder().decode(signatureBase64Url);
			Signature verifier = Signature.getInstance("SHA384withECDSAinP1363Format");
			verifier.initVerify(publicKey);
			verifier.update(signingInput.getBytes(StandardCharsets.UTF_8));
			return verifier.verify(signatureBytes);
		} catch (Exception exception) {
			return false;
		}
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

	private static final int MAX_SKIN_DIMENSION = 128;
	private static final int MAX_SKIN_BLOB_BYTES = 65536;

	@NotNull
	private static SerializedSkin parseSkin(@NotNull JsonObject obj) {
		try {
			String skinId = getStringOr(obj, "SkinId", "Standard_Custom_" + UUID.randomUUID());
			String playFabId = getStringOr(obj, "PlayFabId", "");
			String skinResourcePatch = decodeBase64String(getStringOr(obj, "SkinResourcePatch", ""), DEFAULT_SKIN_RESOURCE_PATCH);
			String skinDataB64 = getStringOr(obj, "SkinData", "");
			int skinWidth = getIntOr(obj, "SkinImageWidth", 64);
			int skinHeight = getIntOr(obj, "SkinImageHeight", 64);
			if (skinDataB64.isEmpty() || skinDataB64.length() > MAX_SKIN_BLOB_BYTES * 2
					|| skinWidth <= 0 || skinHeight <= 0 || skinWidth > MAX_SKIN_DIMENSION || skinHeight > MAX_SKIN_DIMENSION) {
				return createDefaultSkin();
			}
			byte[] skinBytes = Base64.getDecoder().decode(skinDataB64);
			if (skinBytes.length != skinWidth * skinHeight * 4) {
				return createDefaultSkin();
			}
			ImageData skinImage = ImageData.of(skinWidth, skinHeight, skinBytes);

			String capeId = getStringOr(obj, "CapeId", "");
			String capeDataB64 = getStringOr(obj, "CapeData", "");
			ImageData capeImage = ImageData.EMPTY;
			if (!capeDataB64.isEmpty() && capeDataB64.length() <= MAX_SKIN_BLOB_BYTES * 2) {
				int capeWidth = getIntOr(obj, "CapeImageWidth", 64);
				int capeHeight = getIntOr(obj, "CapeImageHeight", 32);
				if (capeWidth > 0 && capeHeight > 0 && capeWidth <= MAX_SKIN_DIMENSION && capeHeight <= MAX_SKIN_DIMENSION) {
					byte[] capeBytes = Base64.getDecoder().decode(capeDataB64);
					if (capeBytes.length == capeWidth * capeHeight * 4) {
						capeImage = ImageData.of(capeWidth, capeHeight, capeBytes);
					}
				}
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
		if (b64 == null || b64.isEmpty() || b64.length() > MAX_SKIN_BLOB_BYTES * 2) {
			return fallback;
		}
		try {
			byte[] decoded = Base64.getDecoder().decode(b64);
			if (decoded.length > MAX_SKIN_BLOB_BYTES) {
				return fallback;
			}
			return new String(decoded, StandardCharsets.UTF_8);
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
		@Nullable
		public final ECPublicKey clientPublicKey;

		private LoginInfo(@NotNull String uuid, @NotNull String username, @NotNull String xuid, @NotNull String joinCode, @NotNull SerializedSkin skin, @Nullable ECPublicKey clientPublicKey) {
			this.uuid = uuid;
			this.username = username;
			this.xuid = xuid;
			this.joinCode = joinCode;
			this.skin = skin;
			this.clientPublicKey = clientPublicKey;
		}
	}
}
