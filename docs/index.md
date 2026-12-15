---
title: Smart Parking Gate System
---

# Smart Parking Gate System

Course project report: Java Swing GUI <-> Arduino over USB Serial

**Student:** Cheri Alex Thomas  
**Group:** 4240z

## 1. Introduction

The Smart Parking Gate System opens a parking barrier automatically when a vehicle approaches.
An Arduino UNO reads an ultrasonic sensor and controls a servo, two LEDs, a buzzer and an LCD.
A Java Swing application connects over USB Serial to show live telemetry and to control the gate.

## 2. Problem statement

Manual parking barriers need a person to operate them, and a barrier that closes at the wrong moment can hit a vehicle.
The system must detect vehicles, move the barrier automatically, report its state to a computer, and never close on an obstacle.

## 3. Objectives

1. Detect a vehicle closer than 15 cm with an ultrasonic sensor.
2. Open and close a barrier with a servo motor.
3. Show status on LEDs, a buzzer and an LCD.
4. Define a simple line-based serial protocol.
5. Build a Java Swing GUI with connect/disconnect, live data, mode selection and manual control.
6. Guarantee obstacle protection on the Arduino itself.
7. Provide a built-in simulator so the GUI can be demonstrated without hardware.

## 4. Hardware

| Component | Pin |
|---|---|
| Arduino UNO R3 | - |
| HC-SR04 ultrasonic sensor | TRIG D9, ECHO D10 |
| SG90 servo | D6 |
| Green LED / Red LED | D4 / D5 |
| Buzzer | D3 |
| LCD 1602 I2C | SDA A4, SCL A5 |

## 5. System design

```
 +-------------------+      USB Serial, 9600 baud       +--------------------+
 |  Java Swing app   | <------------------------------> |  Arduino UNO       |
 |  MainFrame        |   PING / STATUS / OPEN / CLOSE   |  HC-SR04, servo,   |
 |  ParkingConnection|   MODE:AUTO / MODE:MANUAL        |  LEDs, buzzer, LCD |
 |   - SerialConn.   |   DATA:10.2,OPEN,AUTO  (500 ms)  |                    |
 |   - SimulatorConn.|                                  |                    |
 +-------------------+                                  +--------------------+
```

The GUI only uses the `ParkingConnection` interface. `SerialConnection` talks to a real Arduino
through jSerialComm; `SimulatorConnection` behaves like the Arduino sketch, so both look identical to the GUI.

## 6. Working principle

1. Every 100 ms the Arduino triggers the HC-SR04 and converts the echo time to centimetres (`distance = time x 0.0343 / 2`). No echo within 25 ms is reported as 400 cm.
2. Distance below 15 cm means "vehicle detected". A short beep sounds when a vehicle first appears.
3. AUTOMATIC mode: the gate opens at once; it closes 2 seconds after the vehicle has gone.
4. MANUAL mode: only the Java commands OPEN and CLOSE move the gate.
5. Safety: before every close (automatic or manual) the Arduino measures again. If the distance is below 15 cm it keeps the gate open; a CLOSE command is answered with `ERR:OBSTACLE_DETECTED`.
6. Every 500 ms the Arduino sends `DATA:<distance>,<OPEN|CLOSED>,<AUTO|MANUAL>`.

## 7. Serial protocol

| Java -> Arduino | Reply |
|---|---|
| `PING` | `PONG` |
| `STATUS` | `DATA:...` |
| `OPEN` | `ACK:OPEN` |
| `CLOSE` | `ACK:CLOSE` or `ERR:OBSTACLE_DETECTED` |
| `MODE:AUTO` | `ACK:MODE:AUTO` |
| `MODE:MANUAL` | `ACK:MODE:MANUAL` |
| other | `ERR:INVALID_COMMAND` |

## 8. Source code

- Arduino sketch: [`Arduino/SmartParkingGate.ino`](https://github.com/YOUR-USERNAME/smart-parking-gate/blob/main/Arduino/SmartParkingGate.ino)
- Java: [`src/main/java/com/parking`](https://github.com/YOUR-USERNAME/smart-parking-gate/tree/main/src/main/java/com/parking)

## 9. User interface, hardware and screenshots

The Java Swing dashboard has a connection bar (COM port list including SIMULATOR, Refresh Ports, Connect, Disconnect, green/red status indicator),
four status cards (distance, gate, vehicle, mode), gate controls, simulator controls and a time-stamped serial monitor.

**Simulator (rendered by the application's own Swing code, no hardware):**

![Disconnected](screenshots/01-disconnected.png)
![Vehicle detected, gate open (simulator)](screenshots/02-simulator-vehicle-detected.png)
![Obstacle protection: CLOSE refused](screenshots/03-obstacle-protection.png)
![Gate closed after the obstacle is cleared](screenshots/04-gate-closed-manual.png)

**Real hardware (Arduino UNO on COM4):**

![Hardware setup: Arduino UNO, HC-SR04, servo](screenshots/hardware-setup.jpg)
![Dashboard connected to COM4](screenshots/dashboard-live-com4.jpg)
![Live serial monitor: about 236 cm CLOSED, then 5.1 cm OPEN when a hand approaches](screenshots/serial-monitor-live.jpg)
![IntelliJ IDEA project](screenshots/intellij-project.jpg)

Short video of the live test (dashboard reading 236.5 cm CLOSED, then 4.7 cm OPEN / DETECTED): [demo.mp4](demo.mp4)

## 10. Test plan and results

Automated checks of the simulator, the protocol parser and every control of the dashboard (headless) were run during development and passed.
The items below are the manual tests to repeat on your own computer or hardware.
The items marked "to do" must be performed on your own computer or hardware; fill in the result column.

| # | Test | Expected | Result |
|---|---|---|---|
| 1 | Simulator, press Connect | Telemetry every 0.5 s, `PONG` in monitor | to do |
| 2 | AUTO: slider to 10 cm | Vehicle DETECTED, gate OPEN | to do |
| 3 | AUTO: slider to 80 cm | Gate CLOSED after about 2 s | to do |
| 4 | MANUAL: OPEN, slider 10 cm, CLOSE | `ERR:OBSTACLE_DETECTED`, gate stays OPEN | to do |
| 5 | MANUAL: slider 80 cm, CLOSE | `ACK:CLOSE`, gate CLOSED | to do |
| 6 | Disconnect, reconnect | No errors, data resumes | to do |
| 7 | Real Arduino (prototype sketch): dashboard on COM4 | Live distance and gate status shown | Passed (photos and video) |
| 7b | Real Arduino (final sketch): PING | `PONG` | to do |
| 8 | Real Arduino: hand at about 5 cm | Gate OPEN, vehicle DETECTED on the dashboard | Passed (prototype sketch); servo, LEDs, beep and LCD to confirm |
| 9 | Real Arduino: unplug USB while connected | "Connection lost" message, GUI resets | to do |

## 11. Conclusion

The project provides a complete Arduino-to-Java parking gate system with a documented line-based protocol,
Arduino-side obstacle protection, and a simulator that allows demonstration without hardware.
Remaining work: test on physical hardware and add screenshots and results to this report.
