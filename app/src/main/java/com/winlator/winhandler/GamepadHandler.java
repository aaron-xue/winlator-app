package com.winlator.winhandler;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.input.InputManager;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.annotation.NonNull;

import com.winlator.R;
import com.winlator.core.ArrayUtils;
import com.winlator.core.FileUtils;
import com.winlator.inputcontrols.ControlsProfile;
import com.winlator.inputcontrols.ExternalController;
import com.winlator.inputcontrols.GamepadSlot;
import com.winlator.inputcontrols.GamepadState;
import com.winlator.inputcontrols.GamepadVibration;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class GamepadHandler {
    public static final byte DINPUT_MAPPER_TYPE_STANDARD = 0;
    public static final byte DINPUT_MAPPER_TYPE_XINPUT = 1;
    public static final byte AXIS_MODE_X_Y_Z_RZ = 0;
    public static final byte AXIS_MODE_X_Y_RX_RY_Z_RZ = 1;
    private static final byte GAMEPAD_MAX_COUNT = 4;
    private final WinHandler winHandler;
    private final List<Integer> gamepadClients = new CopyOnWriteArrayList<>();
    private byte dinputMapperType = DINPUT_MAPPER_TYPE_XINPUT;
    private final GamepadSlot[] gamepadSlots = new GamepadSlot[GAMEPAD_MAX_COUNT];
    private final ArrayList<ExternalController> connectedControllers = new ArrayList<>(GAMEPAD_MAX_COUNT);
    private GamepadPlayerConfig[] gamepadPlayerConfigs;
    private short[] gamepadModelIds;
    private final AtomicBoolean sendingState = new AtomicBoolean();
    private FakeInputWriter[] fakeInputWriters;
    private String fakeInputBasePath;
    private LocalServerSocket vibrationServer;
    private ExecutorService vibrationExecutor;
    private volatile boolean vibrationRunning;

    private final InputManager.InputDeviceListener inputDeviceListener = new InputManager.InputDeviceListener() {
        @Override
        public void onInputDeviceAdded(int deviceId) {
            onInputDevicesChanged();
        }

        @Override
        public void onInputDeviceRemoved(int deviceId) {
            onInputDevicesChanged();
        }

        @Override
        public void onInputDeviceChanged(int deviceId) {
            onInputDevicesChanged();
        }
    };

    public static class GamepadModel {
        public final String name;
        public final short vendorId;
        public final short productId;

        public GamepadModel(String name, short vendorId, short productId) {
            this.name = name;
            this.vendorId = vendorId;
            this.productId = productId;
        }

        public String identifier() {
            return String.format(Locale.ENGLISH, "VID_%04X&PID_%04X", vendorId, productId);
        }

        @NonNull
        @Override
        public String toString() {
            return name;
        }
    }

    public GamepadHandler(WinHandler winHandler) {
        this.winHandler = winHandler;
    }

    public void start() {
        InputManager inputManager = (InputManager)winHandler.activity.getSystemService(Context.INPUT_SERVICE);
        if (inputManager != null) inputManager.registerInputDeviceListener(inputDeviceListener, new Handler(Looper.getMainLooper()));
    }

    public void stop() {
        InputManager inputManager = (InputManager)winHandler.activity.getSystemService(Context.INPUT_SERVICE);
        if (inputManager != null) inputManager.unregisterInputDeviceListener(inputDeviceListener);
        closeFakeInputWriter();
    }

    private void onInputDevicesChanged() {
        updateGamepadSlots();
        winHandler.handleGamepadHotplug();
    }

    private void updateGamepadSlots() {
        if (gamepadPlayerConfigs == null) {
            SharedPreferences preferences = winHandler.activity.getPreferences();
            gamepadPlayerConfigs = new GamepadPlayerConfig[GAMEPAD_MAX_COUNT];
            for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
                gamepadPlayerConfigs[i] = new GamepadPlayerConfig(preferences.getString("gamepad_player"+i, ""));
            }
        }

        if (gamepadModelIds == null) {
            SharedPreferences preferences = winHandler.activity.getPreferences();
            String gamepadModel = preferences.getString("gamepad_model", null);
            if (gamepadModel != null) {
                gamepadModelIds = new short[]{
                    (short)Integer.parseInt(gamepadModel.substring(4, 8), 16),
                    (short)Integer.parseInt(gamepadModel.substring(13, 17), 16),
                };
            }
            else gamepadModelIds = new short[0];
        }

        ControlsProfile profile = winHandler.activity.getInputControlsView().getProfile();
        boolean useVirtualGamepad = profile != null && profile.isVirtualGamepad();

        for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) gamepadSlots[i] = null;

        synchronized (connectedControllers) {
            ExternalController.updateConnectedControllers(connectedControllers);
        }

        boolean externalControllerConnected = !connectedControllers.isEmpty();
        winHandler.activity.getInputControlsView().setExternalControllerConnected(externalControllerConnected);

        boolean autoAssign = true;
        for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
            GamepadPlayerConfig config = gamepadPlayerConfigs[i];
            if (config.name.isEmpty()) continue;
            if (config.mode == GamepadPlayerConfig.MODE_EXTERNAL_CONTROLLER) {
                for (ExternalController controller : connectedControllers) {
                    if (controller.getName().equals(config.name)) {
                        gamepadSlots[i] = controller;
                        autoAssign = false;
                        break;
                    }
                }
            }
            else if (useVirtualGamepad && profile.getName().equals(config.name)) {
                gamepadSlots[i] = profile;
                autoAssign = false;
            }
        }

        if (autoAssign) {
            int index = 0;
            for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
                if (gamepadSlots[i] != null) continue;
                gamepadSlots[i] = index < connectedControllers.size() ? connectedControllers.get(index) : null;
                index++;
            }
            if (useVirtualGamepad && !externalControllerConnected) gamepadSlots[0] = profile;
        }
    }

    private boolean isAnyGamepadConnected() {
        for (GamepadSlot gamepadSlot : gamepadSlots) if (gamepadSlot != null) return true;
        return false;
    }

    public void handleGetGamepadRequest(int port) {
        updateGamepadSlots();

        int clientIndex = gamepadClients.indexOf(port);
        if (isAnyGamepadConnected()) {
            if (clientIndex == -1) gamepadClients.add(port);
        }
        else if (clientIndex != -1) gamepadClients.remove(clientIndex);

        sendGamepadList(port);
    }

    public void handleGamepadHotplug(int busPort) {
        updateGamepadSlots();

        int busIndex = gamepadClients.indexOf(busPort);
        if (isAnyGamepadConnected()) {
            if (busIndex == -1) gamepadClients.add(busPort);
        }
        else if (busIndex != -1) gamepadClients.remove(busIndex);

        for (int port : gamepadClients) sendGamepadList(port);
    }

    private void sendGamepadList(int port) {
        winHandler.addAction(() -> {
            final ByteBuffer buffer = winHandler.sendData;
            buffer.rewind();
            buffer.put(RequestCodes.GET_GAMEPAD);

            int buttonCount = 0;
            int axisMode = -1;

            if (dinputMapperType == DINPUT_MAPPER_TYPE_XINPUT) {
                buttonCount = 10;
                axisMode = AXIS_MODE_X_Y_RX_RY_Z_RZ;
            }
            else if (dinputMapperType == DINPUT_MAPPER_TYPE_STANDARD) {
                buttonCount = 12;
                axisMode = AXIS_MODE_X_Y_Z_RZ;
            }

            for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
                buffer.position(i * 60 + 1);
                if (gamepadSlots[i] != null) {
                    buffer.put((byte)1);
                    buffer.put((byte)buttonCount);
                    buffer.put((byte)axisMode);
                    buffer.put((byte)(gamepadPlayerConfigs != null && gamepadPlayerConfigs[i].vibration ? 1 : 0));

                    if (gamepadModelIds.length == 2) {
                        buffer.putShort(gamepadModelIds[0]);
                        buffer.putShort(gamepadModelIds[1]);
                    }
                    else {
                        buffer.putShort(gamepadSlots[i].getVendorId());
                        buffer.putShort(gamepadSlots[i].getProductId());
                    }

                    String name = gamepadSlots[i].getName();
                    byte[] bytes = name.getBytes();
                    byte nameLength = (byte)Math.min((byte)bytes.length, 48);
                    buffer.put(nameLength);
                    buffer.put(bytes, 0, nameLength);
                }
                else {
                    buffer.put((byte)0);
                    buffer.put((byte)0);
                    buffer.put((byte)0);
                    buffer.put((byte)0);
                    buffer.putShort((short)0);
                    buffer.putShort((short)0);
                    buffer.put((byte)0);
                }
            }

            winHandler.sendPacket(port);
        });
    }

    private void writeStateToBuffer(ByteBuffer buffer, GamepadState state) {
        if (dinputMapperType == DINPUT_MAPPER_TYPE_XINPUT) {
            buffer.putShort(state.buttons);
            buffer.put(state.getPovHat());
            buffer.putShort((short)(state.thumbLX * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbLY * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbRX * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbRY * Short.MAX_VALUE));
            buffer.putShort((short)(state.triggerL * Short.MAX_VALUE));
            buffer.putShort((short)(state.triggerR * Short.MAX_VALUE));
        }
        else if (dinputMapperType == DINPUT_MAPPER_TYPE_STANDARD) {
            short buttons = state.buttons;
            if (state.triggerL > 0) buttons |= (1<<ExternalController.IDX_BUTTON_L2);
            if (state.triggerR > 0) buttons |= (1<<ExternalController.IDX_BUTTON_R2);
            buffer.putShort(buttons);
            buffer.put(state.getPovHat());
            buffer.putShort((short)(state.thumbLX * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbLY * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbRX * Short.MAX_VALUE));
            buffer.putShort((short)(state.thumbRY * Short.MAX_VALUE));
        }
    }

    public void sendGamepadState(final GamepadSlot gamepadSlot) {
        final byte slot = (byte)ArrayUtils.indexOf(gamepadSlots, gamepadSlot);
        if (slot == ArrayUtils.INDEX_NOT_FOUND) return;
        final GamepadState state = gamepadSlot.getGamepadState();

        FakeInputWriter writer = fakeInputWriters != null ? fakeInputWriters[slot] : null;
        if (writer != null) {
            try {
                writer.writeGamepadState(state);
            }
            catch (IOException e) {
                Log.e("GamepadHandler", "FakeInput write failed for slot " + slot, e);
            }
            return;
        }

        // Legacy UDP path, kept as a fallback until the wine SDL2 backend ships.
        if (!winHandler.initReceived || gamepadClients.isEmpty() || sendingState.get()) return;
        final ByteBuffer buffer = winHandler.sendData;
        sendingState.set(true);

        for (final int port : gamepadClients) {
            winHandler.addAction(() -> {
                sendingState.set(false);
                buffer.rewind();
                buffer.put(RequestCodes.GET_GAMEPAD_STATE);
                buffer.put(slot);
                writeStateToBuffer(buffer, state);
                winHandler.sendPacket(port);
            });
        }
    }

    public void handleReleaseGamepadRequest(int port) {
        int index = gamepadClients.indexOf(port);
        if (index != -1) gamepadClients.remove(index);
    }

    public void handleSetGamepadStateRequest(int port) {
        final ByteBuffer buffer = winHandler.receiveData;
        byte slot = buffer.get();
        if (slot < 0 || slot >= GAMEPAD_MAX_COUNT) return;
        int leftMotorSpeed = buffer.getInt();
        int rightMotorSpeed = buffer.getInt();
        int durationMs = buffer.getInt();

        GamepadSlot gamepadSlot = gamepadSlots[slot];
        if (gamepadSlot == null) return;

        GamepadVibration vibration = gamepadSlot.getGamepadVibration();
        vibration.vibrate(leftMotorSpeed, rightMotorSpeed, durationMs);
    }

    private ExternalController getConnectedControllerById(int deviceId) {
        synchronized (connectedControllers) {
            for (ExternalController controller : connectedControllers) {
                if (controller.getDeviceId() == deviceId) return controller;
            }

            return null;
        }
    }

    protected boolean onGenericMotionEvent(MotionEvent event) {
        boolean handled = false;
        ExternalController controller = getConnectedControllerById(event.getDeviceId());
        if (controller != null) {
            handled = controller.updateStateFromMotionEvent(event);
            if (handled) sendGamepadState(controller);
        }
        return handled;
    }

    protected boolean onKeyEvent(KeyEvent event) {
        boolean handled = false;
        ExternalController controller = getConnectedControllerById(event.getDeviceId());
        if (controller != null && event.getRepeatCount() == 0) {
            int action = event.getAction();

            if (action == KeyEvent.ACTION_DOWN) {
                handled = controller.updateStateFromKeyEvent(event);
            }
            else if (action == KeyEvent.ACTION_UP) {
                handled = controller.updateStateFromKeyEvent(event);
            }

            if (handled) sendGamepadState(controller);
        }
        return handled;
    }

    public byte getDInputMapperType() {
        return dinputMapperType;
    }

    public void setDInputMapperType(byte dinputMapperType) {
        this.dinputMapperType = dinputMapperType;
    }

    public void setFakeInputPath(String fakeInputPath) {
        if (fakeInputPath == null || fakeInputPath.isEmpty()) return;
        this.fakeInputBasePath = fakeInputPath;
        if (fakeInputWriters == null) fakeInputWriters = new FakeInputWriter[GAMEPAD_MAX_COUNT];
        for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
            fakeInputWriters[i] = new FakeInputWriter(fakeInputPath, i);
        }
        updateGamepadSlots();
        startVibrationListener();
        Log.d("GamepadHandler", "FakeInputWriter base path set: " + fakeInputPath);
    }

    public void startVibrationListener() {
        if (vibrationRunning) return;
        vibrationRunning = true;

        vibrationExecutor = Executors.newSingleThreadExecutor();
        vibrationExecutor.execute(() -> {
            try {
                vibrationServer = new LocalServerSocket("winlator_vibration");
                Log.d("GamepadHandler", "Vibration listener started on abstract socket: winlator_vibration");

                while (vibrationRunning) {
                    LocalSocket client = vibrationServer.accept();
                    try {
                        java.io.InputStream is = client.getInputStream();
                        byte[] buffer = new byte[8];
                        int read = is.read(buffer);
                        if (read == 8) {
                            int strong = (buffer[0] & 255) | ((buffer[1] & 255) << 8);
                            int weak = (buffer[2] & 255) | ((buffer[3] & 255) << 8);
                            int durationMs = (buffer[4] & 255) | ((buffer[5] & 255) << 8);
                            int slot = (buffer[6] & 255) | ((buffer[7] & 255) << 8);
                            triggerVibration(strong, weak, durationMs, slot);
                        }
                        client.close();
                    }
                    catch (IOException e) {
                        if (vibrationRunning) Log.e("GamepadHandler", "Vibration client error: " + e.getMessage());
                    }
                }
            }
            catch (IOException e) {
                if (vibrationRunning) Log.e("GamepadHandler", "Vibration listener error: " + e.getMessage());
            }
        });
    }

    private void triggerVibration(int strong, int weak, int durationMs, int slot) {
        if (slot < 0 || slot >= GAMEPAD_MAX_COUNT) return;
        GamepadSlot gamepadSlot = gamepadSlots[slot];
        if (gamepadSlot == null) return;
        gamepadSlot.getGamepadVibration().vibrate(strong, weak, durationMs);
    }

    private void stopVibrationListener() {
        vibrationRunning = false;
        if (vibrationServer != null) {
            try { vibrationServer.close(); }
            catch (IOException ignored) {}
            vibrationServer = null;
        }
        if (vibrationExecutor != null) {
            vibrationExecutor.shutdownNow();
            vibrationExecutor = null;
        }
    }

    public void closeFakeInputWriter() {
        if (fakeInputWriters != null) {
            for (byte i = 0; i < GAMEPAD_MAX_COUNT; i++) {
                if (fakeInputWriters[i] != null) {
                    fakeInputWriters[i].destroy();
                    fakeInputWriters[i] = null;
                }
            }
        }
        FakeInputWriter.releaseAllRingSlots();
        stopVibrationListener();
    }

    public static ArrayList<GamepadModel> loadGamepadModels(Context context) {
        ArrayList<GamepadModel> result = new ArrayList<>();
        result.add(new GamepadModel(context.getString(R.string.default_no_override), (short)0x0001, (short)0x0001));
        try {
            JSONArray jsonArray = new JSONArray(FileUtils.readString(context, "gamepad_models.json"));

            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject item = jsonArray.getJSONObject(i);
                short vendorId = (short)Integer.parseInt(item.getString("vid"), 16);
                short productId = (short)Integer.parseInt(item.getString("pid"), 16);
                result.add(new GamepadModel(item.getString("name"), vendorId, productId));
            }
        }
        catch (JSONException e) {}
        return result;
    }
}