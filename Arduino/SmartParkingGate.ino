/*
  Smart Parking Gate System
  Board:   Arduino UNO R3
  Libraries: Wire (built in), Servo (built in), LiquidCrystal_I2C (install in Library Manager)

  Pins:
    HC-SR04 TRIG -> D9      HC-SR04 ECHO -> D10
    Servo signal -> D6
    Green LED    -> D4 (through resistor)    Red LED -> D5 (through resistor)
    Buzzer       -> D3
    LCD I2C      -> SDA = A4, SCL = A5   (address 0x27, change to 0x3F if the LCD stays blank)

  Serial protocol: 9600 baud, one message per line (ends with newline).
    Java -> Arduino: PING, STATUS, OPEN, CLOSE, MODE:AUTO, MODE:MANUAL
    Arduino -> Java: PONG, ACK:OPEN, ACK:CLOSE, ACK:MODE:AUTO, ACK:MODE:MANUAL,
                     ERR:OBSTACLE_DETECTED, ERR:INVALID_COMMAND,
                     DATA:<distance_cm>,<OPEN|CLOSED>,<AUTO|MANUAL>   (every 500 ms)

  Safety: the gate NEVER closes while something is closer than 15 cm.
  This check is done here on the Arduino, in AUTO and in MANUAL mode.
*/

#include <Wire.h>
#include <LiquidCrystal_I2C.h>
#include <Servo.h>

// ---------- Pins ----------
const int TRIG_PIN   = 9;
const int ECHO_PIN   = 10;
const int SERVO_PIN  = 6;
const int GREEN_PIN  = 4;
const int RED_PIN    = 5;
const int BUZZER_PIN = 3;

// ---------- Settings ----------
const float DETECTION_CM          = 15.0;   // vehicle if closer than this
const float NO_ECHO_CM            = 400.0;  // value used when the sensor gets no echo
const int   SERVO_CLOSED_ANGLE    = 0;
const int   SERVO_OPEN_ANGLE      = 90;
const unsigned long MEASURE_MS    = 100;    // read the sensor every 100 ms
const unsigned long TELEMETRY_MS  = 500;    // send DATA every 500 ms
const unsigned long CLOSE_DELAY_MS = 2000;  // AUTO: wait after the vehicle has gone
const int   BUZZER_FREQ_HZ        = 1000;
const int   BUZZER_MS             = 150;

LiquidCrystal_I2C lcd(0x27, 16, 2);
Servo gateServo;

// ---------- State ----------
float distanceCm = NO_ECHO_CM;
bool gateOpen = false;
bool autoMode = true;
bool vehicleDetected = false;
bool lastVehicleDetected = false;
unsigned long lastMeasure = 0;
unsigned long lastTelemetry = 0;
unsigned long lastVehicleSeen = 0;
String inputLine = "";

// ---------- Sensor ----------
// Returns the distance in cm. If there is no echo (timeout) it returns NO_ECHO_CM.
float readDistanceCm() {
  digitalWrite(TRIG_PIN, LOW);
  delayMicroseconds(2);
  digitalWrite(TRIG_PIN, HIGH);
  delayMicroseconds(10);
  digitalWrite(TRIG_PIN, LOW);

  unsigned long duration = pulseIn(ECHO_PIN, HIGH, 25000UL);  // 25 ms timeout
  if (duration == 0) {
    return NO_ECHO_CM;
  }
  return duration * 0.0343 / 2.0;
}

// ---------- Gate ----------
void applyGateOutputs() {
  gateServo.write(gateOpen ? SERVO_OPEN_ANGLE : SERVO_CLOSED_ANGLE);
  digitalWrite(GREEN_PIN, gateOpen ? HIGH : LOW);
  digitalWrite(RED_PIN, gateOpen ? LOW : HIGH);
}

void openGate() {
  gateOpen = true;            // opening is always allowed
  lastVehicleSeen = millis(); // start the hold time used by AUTO mode
  applyGateOutputs();
}

// Safety rule: returns false (and does nothing) if something is within 15 cm.
bool closeGate() {
  float freshDistance = readDistanceCm();   // measure again, do not trust an old value
  if (freshDistance < DETECTION_CM) {
    distanceCm = freshDistance;
    return false;
  }
  gateOpen = false;
  applyGateOutputs();
  return true;
}

// ---------- Output ----------
void sendTelemetry() {
  Serial.print("DATA:");
  Serial.print(distanceCm, 1);
  Serial.print(",");
  Serial.print(gateOpen ? "OPEN" : "CLOSED");
  Serial.print(",");
  Serial.println(autoMode ? "AUTO" : "MANUAL");
}

// Prints text padded with spaces to exactly 16 characters.
void printLcdRow(int row, String text) {
  while (text.length() < 16) {
    text += ' ';
  }
  lcd.setCursor(0, row);
  lcd.print(text.substring(0, 16));
}

void updateLcd() {
  printLcdRow(0, "Dist: " + String(distanceCm, 1) + " cm");
  printLcdRow(1, String(gateOpen ? "Gate:OPEN  " : "Gate:CLOSED") + (autoMode ? " AUTO" : " MAN"));
}

// ---------- Commands from Java ----------
void handleCommand(String cmd) {
  cmd.trim();
  cmd.toUpperCase();

  if (cmd == "PING") {
    Serial.println("PONG");
  } else if (cmd == "STATUS") {
    sendTelemetry();
  } else if (cmd == "OPEN") {
    openGate();
    Serial.println("ACK:OPEN");
  } else if (cmd == "CLOSE") {
    if (closeGate()) {
      Serial.println("ACK:CLOSE");
    } else {
      Serial.println("ERR:OBSTACLE_DETECTED");
    }
  } else if (cmd == "MODE:AUTO") {
    autoMode = true;
    Serial.println("ACK:MODE:AUTO");
  } else if (cmd == "MODE:MANUAL") {
    autoMode = false;
    Serial.println("ACK:MODE:MANUAL");
  } else {
    Serial.println("ERR:INVALID_COMMAND");
  }
  updateLcd();
}

// Collects characters until a newline, then runs the command.
void readSerial() {
  while (Serial.available() > 0) {
    char c = Serial.read();
    if (c == '\n') {
      if (inputLine.length() > 0) {
        handleCommand(inputLine);
      }
      inputLine = "";
    } else if (c != '\r') {
      if (inputLine.length() < 40) {
        inputLine += c;
      } else {
        inputLine = "";   // too long: discard
      }
    }
  }
}

// ---------- Setup and loop ----------
void setup() {
  Serial.begin(9600);
  pinMode(TRIG_PIN, OUTPUT);
  pinMode(ECHO_PIN, INPUT);
  pinMode(GREEN_PIN, OUTPUT);
  pinMode(RED_PIN, OUTPUT);
  pinMode(BUZZER_PIN, OUTPUT);

  gateServo.attach(SERVO_PIN);
  gateOpen = false;
  applyGateOutputs();

  lcd.init();
  lcd.backlight();
  printLcdRow(0, "Smart Parking");
  printLcdRow(1, "Gate System");
  delay(1200);

  distanceCm = readDistanceCm();
  updateLcd();
}

void loop() {
  unsigned long now = millis();

  readSerial();

  // 1. Measure
  if (now - lastMeasure >= MEASURE_MS) {
    lastMeasure = now;
    distanceCm = readDistanceCm();
    vehicleDetected = (distanceCm < DETECTION_CM);

    if (vehicleDetected) {
      lastVehicleSeen = now;
    }
    // Short beep when a vehicle has just arrived (works in both modes)
    if (vehicleDetected && !lastVehicleDetected) {
      tone(BUZZER_PIN, BUZZER_FREQ_HZ, BUZZER_MS);
    }
    lastVehicleDetected = vehicleDetected;

    // 2. Automatic mode
    if (autoMode) {
      if (vehicleDetected && !gateOpen) {
        openGate();
      } else if (!vehicleDetected && gateOpen && (now - lastVehicleSeen >= CLOSE_DELAY_MS)) {
        closeGate();   // the safety check inside closeGate() still applies
      }
    }
    updateLcd();
  }

  // 3. Telemetry
  if (now - lastTelemetry >= TELEMETRY_MS) {
    lastTelemetry = now;
    sendTelemetry();
  }
}
