package micheal65536.fountain;

import org.geysermc.mcprotocollib.protocol.MinecraftProtocol;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftCodec;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftCodecHelper;
import org.geysermc.mcprotocollib.protocol.codec.MinecraftPacketSerializer;
import org.geysermc.mcprotocollib.protocol.codec.PacketCodec;
import org.geysermc.mcprotocollib.protocol.codec.PacketStateCodec;
import org.geysermc.mcprotocollib.protocol.data.ProtocolState;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundRemoveMobEffectPacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.ClientboundUpdateMobEffectPacket;
import com.github.steveice10.mc.auth.data.GameProfile;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntry;
import org.geysermc.mcprotocollib.protocol.data.game.PlayerListEntryAction;
import org.geysermc.mcprotocollib.protocol.data.game.entity.player.GameMode;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundPlayerInfoUpdatePacket;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.entity.spawn.ClientboundAddEntityPacket;
import org.geysermc.mcprotocollib.network.codec.PacketDefinition;
import org.geysermc.mcprotocollib.network.packet.Packet;
import org.geysermc.mcprotocollib.network.packet.PacketProtocol;
import org.geysermc.mcprotocollib.network.tcp.TcpClientSession;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import org.apache.logging.log4j.LogManager;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.v425_genoa.Bedrock_v425_Genoa;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacketHandler;
import org.cloudburstmc.protocol.bedrock.packet.ClientToServerHandshakePacket;
import org.cloudburstmc.protocol.bedrock.packet.LoginPacket;
import org.cloudburstmc.protocol.bedrock.packet.ServerToClientHandshakePacket;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.cloudburstmc.protocol.common.PacketSignal;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import io.netty.buffer.ByteBuf;

import micheal65536.fountain.connector.PlayerConnectorPluginWrapper;
import micheal65536.fountain.connector.plugin.ConnectorPlugin;
import micheal65536.fountain.connector.plugin.PlayerLoginInfo;
import micheal65536.fountain.utils.LoginUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.SecretKey;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

public class SessionsManager {
	private static final ConcurrentHashMap<String, LoginUtils.LoginInfo> ACTIVE_LOGIN_INFOS = new ConcurrentHashMap<>();

	@org.jetbrains.annotations.Nullable
	public static LoginUtils.LoginInfo getActiveLoginInfo(@NotNull String key) {
		return ACTIVE_LOGIN_INFOS.get(key.toLowerCase(Locale.ROOT));
	}
	private static final PacketCodec MINECRAFT_CODEC_WITH_CUSTOM_ENTITY_SUPPORT = createCustomCodec();

	private final String serverAddress;
	private final int serverPort;
	private final ConnectorPlugin connectorPlugin;
	private final boolean useUUIDAsUsername;
	private final boolean requireChainAuth;
	@Nullable
	private ECPublicKey authPublicKey;

	private final ReentrantLock lock = new ReentrantLock(true);

	private static final int MAX_PENDING_SESSIONS = 128;
	private static final long LOGIN_TIMEOUT_MS = 15_000L;

	private boolean acceptNewConnection = true;
	private final HashSet<LoginBedrockPacketHandler> pendingSessions = new HashSet<>();
	private final HashSet<ActiveSession> activeSessions = new HashSet<>();
	private final HashSet<ClosedSessionBedrockPacketHandler> closedSessions = new HashSet<>();

	public SessionsManager(@NotNull String serverAddress, int serverPort, @NotNull ConnectorPlugin connectorPlugin, boolean useUUIDAsUsername) {
		this(serverAddress, serverPort, connectorPlugin, useUUIDAsUsername, null, false);
	}

	public SessionsManager(@NotNull String serverAddress, int serverPort, @NotNull ConnectorPlugin connectorPlugin, boolean useUUIDAsUsername, @Nullable ECPublicKey authPublicKey) {
		this(serverAddress, serverPort, connectorPlugin, useUUIDAsUsername, authPublicKey, authPublicKey != null);
	}

	public SessionsManager(@NotNull String serverAddress, int serverPort, @NotNull ConnectorPlugin connectorPlugin, boolean useUUIDAsUsername, @Nullable ECPublicKey authPublicKey, boolean requireChainAuth) {
		this.serverAddress = serverAddress;
		this.serverPort = serverPort;
		this.connectorPlugin = connectorPlugin;
		this.useUUIDAsUsername = useUUIDAsUsername;
		this.authPublicKey = authPublicKey;
		this.requireChainAuth = requireChainAuth || authPublicKey != null;
	}

	public void newClientConnection(@NotNull BedrockServerSession bedrockServerSession) {
		this.lock.lock();

		LogManager.getLogger().info("New connection from {}", bedrockServerSession.getPeer().getSocketAddress());

		if (!this.acceptNewConnection) {
			LogManager.getLogger().info("Rejecting connection as we are shutting down");
			this.lock.unlock();
			return;
		}

		if (this.pendingSessions.size() >= MAX_PENDING_SESSIONS) {
			LogManager.getLogger().warn("Rejecting connection from {} because pending session limit ({}) was reached", bedrockServerSession.getPeer().getSocketAddress(), MAX_PENDING_SESSIONS);
			bedrockServerSession.disconnect();
			this.lock.unlock();
			return;
		}

		bedrockServerSession.setCodec(Bedrock_v425_Genoa.CODEC);
		bedrockServerSession.getPeer().getCodecHelper().setBlockDefinitions(Main.BLOCK_DEFINITION_REGISTRY);
		bedrockServerSession.getPeer().getCodecHelper().setItemDefinitions(Main.ITEM_DEFINITION_REGISTRY);

		LoginBedrockPacketHandler loginBedrockPacketHandler = new LoginBedrockPacketHandler(bedrockServerSession);
		this.pendingSessions.add(loginBedrockPacketHandler);
		bedrockServerSession.setPacketHandler(loginBedrockPacketHandler);

		Thread.ofVirtual().start(() -> {
			try {
				Thread.sleep(LOGIN_TIMEOUT_MS);
			} catch (InterruptedException ignored) {
				return;
			}
			this.lock.lock();
			try {
				if (this.pendingSessions.contains(loginBedrockPacketHandler)) {
					LogManager.getLogger().warn("Pending session timed out during login");
					this.disconnectPending(loginBedrockPacketHandler);
				}
			} finally {
				this.lock.unlock();
			}
		});

		this.lock.unlock();
	}

	private void handleLogin(@NotNull LoginBedrockPacketHandler loginBedrockPacketHandler, @NotNull LoginPacket loginPacket) {
		this.lock.lock();

		if (this.requireChainAuth && this.authPublicKey == null) {
			try {
				String keyBase64 = this.connectorPlugin.getAuthPublicKey();
				if (keyBase64 == null || keyBase64.isBlank()) {
					LogManager.getLogger().warn("Chain auth required but connector plugin returned no auth public key");
					this.disconnectPending(loginBedrockPacketHandler);
					this.lock.unlock();
					return;
				}
				this.authPublicKey = LoginUtils.parsePublicKey(keyBase64.trim());
				LogManager.getLogger().info("Loaded Bedrock auth public key from connector plugin");
			} catch (Exception exception) {
				LogManager.getLogger().warn("Failed to load Bedrock auth public key from connector plugin", exception);
				this.disconnectPending(loginBedrockPacketHandler);
				this.lock.unlock();
				return;
			}
		}

		LoginUtils.LoginInfo loginInfo = LoginUtils.getLoginInfo(loginPacket, this.authPublicKey);
		if (loginInfo == null) {
			LogManager.getLogger().warn("Could not verify login info from login packet");
			this.disconnectPending(loginBedrockPacketHandler);
			this.lock.unlock();
			return;
		}
		if (this.authPublicKey != null) {
			if (loginInfo.clientPublicKey == null) {
				LogManager.getLogger().warn("Verified login info missing client public key");
				this.disconnectPending(loginBedrockPacketHandler);
				this.lock.unlock();
				return;
			}
			try {
				KeyPair serverKeyPair = EncryptionUtils.createKeyPair();
				byte[] salt = EncryptionUtils.generateRandomToken();
				SecretKey secretKey = EncryptionUtils.getSecretKey(serverKeyPair.getPrivate(), loginInfo.clientPublicKey, salt);
				String handshakeJwt = EncryptionUtils.createHandshakeJwt(serverKeyPair, salt);

				loginBedrockPacketHandler.pendingLoginInfo = loginInfo;

				ServerToClientHandshakePacket handshakePacket = new ServerToClientHandshakePacket();
				handshakePacket.setJwt(handshakeJwt);
				loginBedrockPacketHandler.bedrockServerSession.sendPacketImmediately(handshakePacket);
				loginBedrockPacketHandler.bedrockServerSession.enableEncryption(secretKey);
			} catch (Exception exception) {
				LogManager.getLogger().warn("Failed to initiate Bedrock encryption handshake for {} {}", loginInfo.username, loginInfo.uuid, exception);
				this.disconnectPending(loginBedrockPacketHandler);
			}
			this.lock.unlock();
			return;
		}

		this.completeLoginLocked(loginBedrockPacketHandler, loginInfo);
		this.lock.unlock();
	}

	private void handleClientHandshake(@NotNull LoginBedrockPacketHandler loginBedrockPacketHandler) {
		this.lock.lock();
		LoginUtils.LoginInfo loginInfo = loginBedrockPacketHandler.pendingLoginInfo;
		if (loginInfo == null) {
			LogManager.getLogger().warn("Received ClientToServerHandshakePacket before LoginPacket");
			this.disconnectPending(loginBedrockPacketHandler);
			this.lock.unlock();
			return;
		}
		loginBedrockPacketHandler.pendingLoginInfo = null;
		this.completeLoginLocked(loginBedrockPacketHandler, loginInfo);
		this.lock.unlock();
	}

	private void completeLoginLocked(@NotNull LoginBedrockPacketHandler loginBedrockPacketHandler, @NotNull LoginUtils.LoginInfo loginInfo) {
		if (this.activeSessions.stream().anyMatch(activeSession -> activeSession.uuid.equals(loginInfo.uuid))) {
			LogManager.getLogger().warn("Multiple player logins with the same UUID {} {}", loginInfo.username, loginInfo.uuid);
			this.disconnectPending(loginBedrockPacketHandler);
			return;
		}
		try {
			boolean accepted = this.connectorPlugin.onPlayerConnected(new PlayerLoginInfo(loginInfo.uuid, loginInfo.joinCode));
			if (!accepted) {
				LogManager.getLogger().warn("Connector plugin rejected player login for {} {}", loginInfo.username, loginInfo.uuid);
				this.disconnectPending(loginBedrockPacketHandler);
				return;
			}
		} catch (ConnectorPlugin.ConnectorPluginException exception) {
			LogManager.getLogger().warn("Connector plugin threw exception when handling player login for {} {}", loginInfo.username, loginInfo.uuid, exception);
			this.disconnectPending(loginBedrockPacketHandler);
			return;
		}
		this.pendingSessions.remove(loginBedrockPacketHandler);
		LogManager.getLogger().info("Player logged in {} {}", loginInfo.username, loginInfo.uuid);

		MinecraftProtocol javaProtocol = new MinecraftProtocol(MINECRAFT_CODEC_WITH_CUSTOM_ENTITY_SUPPORT, this.useUUIDAsUsername ? loginInfo.uuid : loginInfo.username);
		TcpClientSession tcpClientSession = new TcpClientSession(this.serverAddress, this.serverPort, javaProtocol);

		PlayerSession playerSession = new PlayerSession(loginBedrockPacketHandler.bedrockServerSession, tcpClientSession, new PlayerConnectorPluginWrapper(this.connectorPlugin, loginInfo.uuid), this::onSessionClosed);
		ACTIVE_LOGIN_INFOS.put(loginInfo.uuid.toLowerCase(Locale.ROOT), loginInfo);
		ACTIVE_LOGIN_INFOS.putIfAbsent(loginInfo.username.toLowerCase(Locale.ROOT), loginInfo);
		this.activeSessions.add(new ActiveSession(loginInfo.uuid, loginInfo.username, playerSession, loginBedrockPacketHandler.bedrockServerSession));

		playerSession.mutex.lock();
		loginBedrockPacketHandler.bedrockServerSession.setPacketHandler(new ClientPacketHandler(playerSession));
		tcpClientSession.addListener(new ServerPacketHandler(playerSession));
		tcpClientSession.connect(true);
		playerSession.mutex.unlock();
	}

	private void onSessionClosed(PlayerSession playerSession) {
		this.lock.lock();
		ActiveSession activeSession = this.activeSessions.stream().filter(activeSession1 -> activeSession1.playerSession == playerSession).findAny().orElse(null);
		if (activeSession != null) {
			this.activeSessions.remove(activeSession);
			LoginUtils.LoginInfo removedInfo = ACTIVE_LOGIN_INFOS.remove(activeSession.uuid.toLowerCase(Locale.ROOT));
			if (removedInfo != null) {
				ACTIVE_LOGIN_INFOS.remove(activeSession.username.toLowerCase(Locale.ROOT), removedInfo);
			}

			if (activeSession.bedrockServerSession.isConnected()) {
				ClosedSessionBedrockPacketHandler closedSessionBedrockPacketHandler = new ClosedSessionBedrockPacketHandler(activeSession.bedrockServerSession);
				this.closedSessions.add(closedSessionBedrockPacketHandler);
				activeSession.bedrockServerSession.setPacketHandler(closedSessionBedrockPacketHandler);
			}

			LogManager.getLogger().info("Session has been closed {}", activeSession.uuid);
		}
		this.lock.unlock();
	}

	private void disconnectPending(@NotNull LoginBedrockPacketHandler loginBedrockPacketHandler) {
		this.lock.lock();
		if (this.pendingSessions.remove(loginBedrockPacketHandler)) {
			LogManager.getLogger().info("Pending session has disconnected");
			try {
				loginBedrockPacketHandler.bedrockServerSession.disconnect();
			} catch (IllegalStateException exception) {
				// empty
			}
		}
		this.lock.unlock();
	}

	private void disconnectClosed(@NotNull ClosedSessionBedrockPacketHandler closedSessionBedrockPacketHandler) {
		this.lock.lock();
		if (this.closedSessions.remove(closedSessionBedrockPacketHandler)) {
			LogManager.getLogger().info("Closed session has finished disconnecting");
			try {
				closedSessionBedrockPacketHandler.bedrockServerSession.disconnect();
			} catch (IllegalStateException exception) {
				// empty
			}
		}
		this.lock.unlock();
	}

	public void shutdown() {
		this.lock.lock();

		LogManager.getLogger().info("Shutting down");

		this.acceptNewConnection = false;

		LoginBedrockPacketHandler[] pendingSessions = this.pendingSessions.toArray(new LoginBedrockPacketHandler[0]);
		ActiveSession[] activeSessions = this.activeSessions.toArray(new ActiveSession[0]);

		this.lock.unlock();

		LogManager.getLogger().info("Disconnecting {} remaining pending sessions", pendingSessions.length);
		for (LoginBedrockPacketHandler loginBedrockPacketHandler : pendingSessions) {
			loginBedrockPacketHandler.bedrockServerSession.disconnect("", true);
		}

		LogManager.getLogger().info("Disconnecting {} remaining active sessions", activeSessions.length);
		for (ActiveSession activeSession : activeSessions) {
			activeSession.playerSession.mutex.lock();
			activeSession.playerSession.disconnect(true);
			activeSession.playerSession.mutex.unlock();
		}

		this.lock.lock();
		if (!this.closedSessions.isEmpty()) {
			LogManager.getLogger().info("Waiting 20 seconds for {} remaining closed sessions to disconnect", this.closedSessions.size());
			long waitStartTime = System.nanoTime();
			while (!this.closedSessions.isEmpty() && System.nanoTime() < waitStartTime + 20 * 1000000000l) {
				this.lock.unlock();

				try {
					Thread.sleep(1000);
				} catch (InterruptedException exception) {
					// empty
				}

				this.lock.lock();
			}

			ClosedSessionBedrockPacketHandler[] closedSessions = this.closedSessions.toArray(new ClosedSessionBedrockPacketHandler[0]);
			this.closedSessions.clear();
			this.lock.unlock();

			if (closedSessions.length > 0) {
				LogManager.getLogger().info("Forcibly disconnecting {} remaining closed sessions", closedSessions.length);
				for (ClosedSessionBedrockPacketHandler closedSessionBedrockPacketHandler : closedSessions) {
					closedSessionBedrockPacketHandler.bedrockServerSession.disconnect("", true);
				}
			}

			this.lock.lock();
		} else {
			LogManager.getLogger().info("No remaining closed sessions to disconnect");
		}

		LogManager.getLogger().info("Shutdown complete");

		this.lock.unlock();
	}

	private class ActiveSession {
		private final String uuid;
		private final String username;
		private final PlayerSession playerSession;
		private final BedrockServerSession bedrockServerSession;

		public ActiveSession(String uuid, String username, PlayerSession playerSession, BedrockServerSession bedrockServerSession) {
			this.uuid = uuid;
			this.username = username;
			this.playerSession = playerSession;
			this.bedrockServerSession = bedrockServerSession;
		}
	}

	private class LoginBedrockPacketHandler implements BedrockPacketHandler {
		private final BedrockServerSession bedrockServerSession;
		@Nullable
		private LoginUtils.LoginInfo pendingLoginInfo;

		public LoginBedrockPacketHandler(BedrockServerSession bedrockServerSession) {
			this.bedrockServerSession = bedrockServerSession;
		}

		@Override
		public PacketSignal handlePacket(BedrockPacket packet) {
			LogManager.getLogger().debug("[Bedrock -> Bridge (login)] {}", packet.getClass().getSimpleName());
			if (packet instanceof LoginPacket) {
				if (this.pendingLoginInfo != null) {
					LogManager.getLogger().warn("Received duplicate LoginPacket during handshake");
					SessionsManager.this.disconnectPending(this);
				} else {
					SessionsManager.this.handleLogin(this, (LoginPacket) packet);
				}
			} else if (packet instanceof ClientToServerHandshakePacket) {
				SessionsManager.this.handleClientHandshake(this);
			} else {
				LogManager.getLogger().warn("Received non-login packet during login phase");
				SessionsManager.this.disconnectPending(this);
			}
			return PacketSignal.HANDLED;
		}

		@Override
		public void onDisconnect(String reason) {
			LogManager.getLogger().info("Client disconnected during login phase: {}", reason);
			SessionsManager.this.disconnectPending(this);
		}
	}

	private class ClosedSessionBedrockPacketHandler implements BedrockPacketHandler {
		private final BedrockServerSession bedrockServerSession;

		public ClosedSessionBedrockPacketHandler(BedrockServerSession bedrockServerSession) {
			this.bedrockServerSession = bedrockServerSession;
		}

		@Override
		public PacketSignal handlePacket(BedrockPacket packet) {
			LogManager.getLogger().warn("Received packet after close: {}", packet.getClass().getSimpleName());
			return PacketSignal.HANDLED;
		}

		@Override
		public void onDisconnect(String reason) {
			LogManager.getLogger().info("Client has finished disconnecting: {}", reason);
			SessionsManager.this.disconnectClosed(this);
		}
	}

	@SuppressWarnings("unchecked")
	private static PacketCodec createCustomCodec() {
		try {
			PacketCodec.Builder packetCodecBuilder = MinecraftCodec.CODEC.toBuilder();

			// this ugly mess is to allow replacing existing packets with our custom
			// subclasses that allow for non-vanilla IDs/content
			Field stateProtocolsField = PacketCodec.Builder.class.getDeclaredField("stateProtocols");
			stateProtocolsField.setAccessible(true);
			EnumMap<ProtocolState, PacketStateCodec> stateProtocols = (EnumMap<ProtocolState, PacketStateCodec>) stateProtocolsField.get(packetCodecBuilder);
			PacketStateCodec packetStateCodec = stateProtocols.get(ProtocolState.GAME);
			Field clientboundField = PacketProtocol.class.getDeclaredField("clientbound");
			Field clientboundIdsField = PacketProtocol.class.getDeclaredField("clientboundIds");
			clientboundField.setAccessible(true);
			clientboundIdsField.setAccessible(true);
			Int2ObjectMap<PacketDefinition<? extends Packet, ?>> clientbound = (Int2ObjectMap<PacketDefinition<? extends Packet, ?>>) clientboundField.get(packetStateCodec);
			Map<Class<? extends Packet>, Integer> clientboundIds = (Map<Class<? extends Packet>, Integer>) clientboundIdsField.get(packetStateCodec);

			int id = clientboundIds.get(ClientboundAddEntityPacket.class);
			clientbound.put(id, new PacketDefinition<>(id, ClientboundAddEntityCustomPacket.class, new MinecraftPacketSerializer<>(ClientboundAddEntityCustomPacket::readUnchecked)));
			clientboundIds.put(ClientboundAddEntityCustomPacket.class, id);

			id = clientboundIds.get(ClientboundUpdateMobEffectPacket.class);
			clientbound.put(id, new PacketDefinition<>(id, ClientboundUpdateMobEffectCustomPacket.class, new MinecraftPacketSerializer<>(ClientboundUpdateMobEffectCustomPacket::readUnchecked)));
			clientboundIds.put(ClientboundUpdateMobEffectCustomPacket.class, id);

			id = clientboundIds.get(ClientboundRemoveMobEffectPacket.class);
			clientbound.put(id, new PacketDefinition<>(id, ClientboundRemoveMobEffectCustomPacket.class, new MinecraftPacketSerializer<>(ClientboundRemoveMobEffectCustomPacket::readUnchecked)));
			clientboundIds.put(ClientboundRemoveMobEffectCustomPacket.class, id);

			id = clientboundIds.get(ClientboundPlayerInfoUpdatePacket.class);
			clientbound.put(id, new PacketDefinition<>(id, ClientboundPlayerInfoUpdatePacket.class, new MinecraftPacketSerializer<>(SessionsManager::readClientboundPlayerInfoUpdatePacketUnchecked)));
			clientboundIds.put(ClientboundPlayerInfoUpdatePacket.class, id);

			return packetCodecBuilder.build();
		} catch (Exception exception) {
			throw new AssertionError(exception);
		}
	}

	private static ClientboundPlayerInfoUpdatePacket readClientboundPlayerInfoUpdatePacketUnchecked(ByteBuf in, MinecraftCodecHelper helper) {
		try {
			return readClientboundPlayerInfoUpdatePacket(in, helper);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static ClientboundPlayerInfoUpdatePacket readClientboundPlayerInfoUpdatePacket(ByteBuf in, MinecraftCodecHelper helper) throws IOException {
		EnumSet<PlayerListEntryAction> actions = helper.readEnumSet(in, PlayerListEntryAction.VALUES);
		PlayerListEntry[] entries = new PlayerListEntry[helper.readVarInt(in)];

		for (int index = 0; index < entries.length; index++) {
			PlayerListEntry entry = new PlayerListEntry(helper.readUUID(in));

			for (PlayerListEntryAction action : actions) {
				switch (action) {
				case ADD_PLAYER -> {
					GameProfile profile = new GameProfile(entry.getProfileId(), helper.readString(in, 36));
					int propertyCount = helper.readVarInt(in);
					List<GameProfile.Property> properties = new ArrayList<>();
					for (int propertyIndex = 0; propertyIndex < propertyCount; propertyIndex++) {
						properties.add(helper.readProperty(in));
					}
					profile.setProperties(properties);
					entry.setProfile(profile);
				}
				case INITIALIZE_CHAT -> {
					if (in.readBoolean()) {
						entry.setSessionId(helper.readUUID(in));
						entry.setExpiresAt(in.readLong());
						byte[] keySignature = helper.readByteArray(in);
						try {
							KeyFactory keyFactory = KeyFactory.getInstance("RSA");
							entry.setPublicKey(keyFactory.generatePublic(new X509EncodedKeySpec(helper.readByteArray(in))));
						} catch (GeneralSecurityException exception) {
							throw new IOException("Could not decode public key.", exception);
						}
						entry.setKeySignature(keySignature);
					}
				}
				case UPDATE_GAME_MODE -> entry.setGameMode(GameMode.byId(helper.readVarInt(in)));
				case UPDATE_LISTED -> entry.setListed(in.readBoolean());
				case UPDATE_LATENCY -> entry.setLatency(helper.readVarInt(in));
				case UPDATE_DISPLAY_NAME -> entry.setDisplayName(helper.readNullable(in, helper::readComponent));
				}
			}

			entries[index] = entry;
		}

		return new ClientboundPlayerInfoUpdatePacket(actions, entries);
	}
}
