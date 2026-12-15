# Smart Parking Gate System

Student: Cheri Alex Thomas, group 4240z

A university course project: an Arduino UNO detects an approaching vehicle with an
ultrasonic sensor and opens a parking barrier (servo). A Java Swing desktop application
monitors and controls the gate over **USB Serial** (jSerialComm).
The application also contains a **built-in SIMULATOR**, so the complete GUI can be
demonstrated **without any hardware**.

> **Testing status (honest summary)** - see [Testing status](#testing-status) at the end.
> The Arduino sketch and the real serial connection have **not** been tested on physical hardware.

## 1. How it works

- The HC-SR04 measures the distance every 100 ms. Closer than **15 cm** = vehicle detected.
- **AUTOMATIC mode:** vehicle detected -> gate opens. Vehicle gone for 2 seconds -> gate closes.
- **MANUAL mode:** the gate only moves when you press OPEN GATE / CLOSE GATE in the Java app.
- **Safety (always, in both modes):** the Arduino refuses to close the gate while something is
  closer than 15 cm and answers `ERR:OBSTACLE_DETECTED`. OPEN is always allowed.
- Green LED = gate open, red LED = gate closed. Short beep when a vehicle arrives.
- LCD shows the distance and gate status. Telemetry is sent to Java every 500 ms.

## 2. Hardware

| Component | Arduino pin |
|---|---|
| HC-SR04 TRIG | D9 |
| HC-SR04 ECHO | D10 |
| HC-SR04 VCC / GND | 5V / GND |
| Servo SG90 signal | D6 |
| Servo VCC / GND | 5V / GND |
| Green LED (+) | D4 (through 220-330 ohm resistor) |
| Red LED (+) | D5 (through 220-330 ohm resistor) |
| LED cathodes (-) | GND |
| Buzzer (+) | D3 |
| Buzzer (-) | GND |
| LCD 1602 I2C SDA | A4 |
| LCD 1602 I2C SCL | A5 |
| LCD VCC / GND | 5V / GND |

Notes:
- If your LEDs are KS0016 modules that already contain a resistor, do not add another one.
  Connect the module's S pin to D4 / D5 and the "-" pin to GND.
- The servo can draw enough current to reset the board. Keep wires short; a 100 uF capacitor
  between 5V and GND near the servo helps.
- If the LCD stays blank, change `0x27` to `0x3F` in the sketch and adjust the contrast
  potentiometer on the back of the I2C backpack.

## 3. Software requirements

- JDK 17 or newer
- Maven (IntelliJ IDEA has it built in)
- IntelliJ IDEA (Community Edition is fine)
- Arduino IDE 2.x with the library **LiquidCrystal I2C** (Library Manager) - only needed for real hardware
- Internet access the first time, so Maven can download jSerialComm

## 4. Open and run in IntelliJ IDEA

1. Unzip `SmartParkingGate.zip`.
2. IntelliJ: **File > Open** and select the `SmartParkingGate` folder (the one containing `pom.xml`).
   Choose **Open as Project** and trust the project.
3. Wait until Maven finishes downloading (progress bar at the bottom right).
4. **File > Project Structure > Project**: set the SDK to JDK 17 or newer.
5. Open `src/main/java/com/parking/Main.java` and click the green arrow next to `main` > **Run**.

## 5. Run the simulator (no Arduino needed)

1. Start the application. In **COM port**, choose `SIMULATOR` and press **Connect**.
   The status indicator turns green. The *Simulator Controls* panel appears when SIMULATOR is selected.
2. The distance changes automatically (a vehicle approaches and leaves). Watch the four cards and the gate.
3. Demo scenarios:
   - **Automatic mode:** press **Simulate Vehicle** (distance 10 cm): VEHICLE = DETECTED and the gate opens immediately.
     Press **Clear Vehicle** (80 cm): VEHICLE = NOT DETECTED, the gate closes after about 2 seconds.
   - **Slider:** drag it between 0 and 100 cm. Below 15 cm counts as a vehicle.
   - **Manual mode:** select *Manual*, then use **OPEN GATE** / **CLOSE GATE**.
     (Pressing OPEN GATE or CLOSE GATE while in Automatic mode switches to Manual first, so the buttons always work.)
   - **Obstacle safety:** press **Simulate Vehicle**, then **CLOSE GATE**. The gate stays open, a red warning appears
     and the monitor shows `ERR:OBSTACLE_DETECTED`. Press **Clear Vehicle**, then **CLOSE GATE** again: it closes.
   - Moving the slider or pressing a vehicle button switches off *Animate*. Tick it to restart the animation.
4. The **Serial Monitor** shows every message with a timestamp (`->` sent, `<-` received).
   **Hide DATA lines** removes the 500 ms telemetry; **Clear Log** empties the monitor.

## 5a. The user interface

![Vehicle detected, gate open](screenshots/02-simulator-vehicle-detected.png)
![Obstacle protection](screenshots/03-obstacle-protection.png)

| Area | Contents |
|---|---|
| Top | Title, COM port list (with SIMULATOR), Refresh Ports, Connect, Disconnect, connection indicator (green = connected, red = disconnected) |
| Four cards | DISTANCE, GATE STATUS (OPEN green / CLOSED red), VEHICLE STATUS (NOT DETECTED green / DETECTED red), OPERATING MODE |
| Gate controls | Green OPEN GATE, red CLOSE GATE, Automatic / Manual selection, warning line |
| Simulator controls | Slider 0-100 cm, value, Simulate Vehicle, Clear Vehicle, Animate (visible when SIMULATOR is selected) |
| Bottom | Serial monitor with timestamps, Clear Log, Hide DATA lines |

The window can be resized; the serial monitor grows with it.

## 5b. Real hardware photos

Photos and a short video of the live test on COM4 are in `screenshots/` and `docs/demo.mp4`
(hardware setup, dashboard with live data, serial monitor, IntelliJ project).

## 6. Connect a real Arduino

1. Open `Arduino/SmartParkingGate.ino` in the Arduino IDE.
2. **Sketch > Include Library > Manage Libraries...**, install **LiquidCrystal I2C**.
3. Select **Tools > Board > Arduino UNO** and the correct port, then press **Upload**.
4. **Close the Arduino IDE Serial Monitor** (only one program can use the port).
5. In the Java app press **Refresh**, choose the port (e.g. `COM3`) and press **Connect**.
   Connecting takes about 2 seconds because the UNO restarts when the port opens.
6. Linux only: you may need `sudo usermod -a -G dialout $USER` and a new login.

## 7. Serial protocol (9600 baud, one message per line, ends with newline)

| Java -> Arduino | Meaning | Arduino reply |
|---|---|---|
| `PING` | Connection test | `PONG` |
| `STATUS` | Ask for current data | `DATA:...` |
| `OPEN` | Open the gate (always allowed) | `ACK:OPEN` |
| `CLOSE` | Close the gate | `ACK:CLOSE` or `ERR:OBSTACLE_DETECTED` |
| `MODE:AUTO` | Automatic mode | `ACK:MODE:AUTO` |
| `MODE:MANUAL` | Manual mode | `ACK:MODE:MANUAL` |
| anything else | - | `ERR:INVALID_COMMAND` |

Telemetry, every 500 ms: `DATA:<distance_cm>,<OPEN|CLOSED>,<AUTO|MANUAL>`, for example `DATA:10.2,OPEN,AUTO`.
If the sensor receives no echo, the Arduino reports `400.0` (nothing in front of the sensor).
The Java parser also accepts the older prototype format `236.4,CLOSED` (distance and gate only), so the dashboard works with both sketches.

OPEN and CLOSE are meant for MANUAL mode. If you send them in AUTO mode the Arduino accepts them,
but the automatic logic may move the gate again after the 2-second hold time.
The Java GUI therefore sends `MODE:MANUAL` first when OPEN GATE / CLOSE GATE is pressed in Automatic mode,
and sends `STATUS` after every command so the cards update immediately.

## 8. Build a runnable JAR

```
mvn clean package
java -jar target/smart-parking-gate-1.0.0.jar
```

The JAR contains jSerialComm, so it runs by itself.

## 9. Project structure

```
SmartParkingGate/
  pom.xml
  README.md
  .gitignore
  Arduino/SmartParkingGate.ino
  docs/index.md                      (GitHub Pages report)
  screenshots/                       (put your screenshots here)
  src/main/java/com/parking/
    Main.java                        starts the window
    gui/MainFrame.java               the application window (resizable)
    gui/DashboardPanel.java          the complete dashboard: cards, buttons, simulator controls, monitor
    connection/ParkingConnection.java   interface used by the GUI
    connection/SerialConnection.java    real Arduino (jSerialComm)
    connection/SimulatorConnection.java built-in fake Arduino
    model/ParkingData.java           one telemetry reading
    protocol/ProtocolParser.java     command names + telemetry parsing
```

## 10. Testing status

Performed in the development environment (no Arduino, no physical screen):
- Java sources compile (checked against a small stand-in for jSerialComm, because the real library could not be downloaded there).
- Protocol parser and simulator: automated test of PING/STATUS, OPEN, CLOSE, mode changes, invalid command, obstacle protection in both modes, auto open/close with hold time, 500 ms telemetry, disconnect. All passed.
- Dashboard: an automated test drove the real `DashboardPanel` (in headless mode) and clicked every control:
  Refresh Ports, Connect, Disconnect, OPEN GATE, CLOSE GATE, Automatic, Manual, slider, Simulate Vehicle, Clear Vehicle, Animate, Clear Log, Hide DATA lines;
  it checked the cards, colours-by-state text, warning message, timestamps and immediate updates. All 46 checks passed.
- The screenshots in `screenshots/` were rendered by the application's own Swing code into an image (off-screen). They show the real layout and components,
  but they are not captures of an operating-system window, so window borders and the native look of the combo box and scroll bar may differ on your computer.

**Not performed:**
- `mvn package` and the real jSerialComm library (needs internet access).
- Opening the application in a real on-screen window.
- Compiling or uploading the Arduino sketch, and every test on real hardware (sensor, servo, LCD, serial link, unplug handling).

Please run the checklist in `docs/index.md` (section "Test plan") on your own computer and fill in the results.
