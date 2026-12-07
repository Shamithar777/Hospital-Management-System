#include <Wire.h>
#include <FastIMU.h>
#include <DHT.h>
#include <math.h>

// =================================================
// PIN DEFINITIONS
// =================================================

#define MQ2_PIN A0
#define DHT_PIN 2
#define SW420_PIN 3

#define RED_LED 4
#define YELLOW_LED 5
#define BLUE_LED 6

#define BUTTON_PIN 7
#define BUZZER_PIN 8

#define DHT_TYPE DHT11

// =================================================
// MPU6500
// =================================================

#define MPU_ADDR 0x68

MPU6500 IMU;
AccelData accelData;
calData calib = {0};

// =================================================
// SETTINGS
// =================================================

int gasThreshold = 50;

float temperatureThreshold = 40.0;

// Higher = less sensitive
float impactChangeThreshold = 0.10;

// Prevent repeated MPU impact alarms
unsigned long lastImpactTime = 0;
const unsigned long impactCooldown = 1500;

// SW-420 vibration alert duration
unsigned long lastVibrationTime = 0;
const unsigned long vibrationDuration = 500;

// =================================================
// DHT11
// =================================================

DHT dht(DHT_PIN, DHT_TYPE);

// =================================================
// BUZZER
// =================================================

bool buzzerEnabled = true;
bool lastButtonState = HIGH;

// =================================================
// MPU
// =================================================

bool mpuWorking = false;
float previousAcceleration = 0;

// =================================================
// SETUP
// =================================================

void setup() {

  Serial.begin(9600);

  // =================================================
  // I2C
  // =================================================

  Wire.begin();
  Wire.setClock(400000);
  delay(300);

  // =================================================
  // MPU6500
  // =================================================

  Serial.println();
  Serial.println("==============================");
  Serial.println(" SMART CONSTRUCTION SAFETY");
  Serial.println(" HELMET");
  Serial.println("==============================");

  Serial.println("Starting MPU6500...");

  int error = IMU.init(calib, MPU_ADDR);

  if (error != 0) {
    Serial.print("MPU Init Error: ");
    Serial.println(error);
    while (true);
  }

  // Set accelerometer to +/-2G
  int rangeErr = IMU.setAccelRange(2);

  if (rangeErr != 0) {
    Serial.print("Accel Range Error: ");
    Serial.println(rangeErr);
  } else {
    Serial.println("Accelerometer range set to +/-2G");
  }

  Serial.print("MPU Init Result: ");
  Serial.println(error);

  if (error == 0) {

    Serial.println("MPU initialization successful");

  } else {

    Serial.println("MPU initialization reported an error");
    Serial.println("Using acceleration readings anyway");
  }

  // Sensor confirmed to provide acceleration data
  mpuWorking = true;

  // =================================================
  // SENSOR PINS
  // =================================================

  pinMode(SW420_PIN, INPUT);

  // =================================================
  // LEDS
  // =================================================

  pinMode(RED_LED, OUTPUT);
  pinMode(YELLOW_LED, OUTPUT);
  pinMode(BLUE_LED, OUTPUT);

  // =================================================
  // BUTTON
  // =================================================

  pinMode(BUTTON_PIN, INPUT_PULLUP);

  // =================================================
  // BUZZER
  // =================================================

  pinMode(BUZZER_PIN, OUTPUT);

  // =================================================
  // DHT11
  // =================================================

  dht.begin();

  // =================================================
  // INITIAL OUTPUT
  // =================================================

  digitalWrite(RED_LED, LOW);
  digitalWrite(YELLOW_LED, LOW);
  digitalWrite(BLUE_LED, LOW);
  digitalWrite(BUZZER_PIN, LOW);

  // =================================================
  // INITIAL MPU READING
  // =================================================

  delay(500);

  IMU.update();

  IMU.getAccel(&accelData);

  previousAcceleration =
    sqrt(
      accelData.accelX * accelData.accelX +
      accelData.accelY * accelData.accelY +
      accelData.accelZ * accelData.accelZ
    );

  // =================================================
  // START
  // =================================================

  Serial.println("System Started");
  Serial.println("Buzzer: ON");
  Serial.println();
}

// =================================================
// MAIN LOOP
// =================================================

void loop() {

  // =================================================
  // MQ-2 GAS SENSOR
  // =================================================

  int gasValue = analogRead(MQ2_PIN);

  bool gasDanger =
    gasValue > gasThreshold;

  // =================================================
  // DHT11 TEMPERATURE
  // =================================================

  float temperature =
    dht.readTemperature();

  bool temperatureDanger = false;

  if (!isnan(temperature)) {

    temperatureDanger =
      temperature > temperatureThreshold;
  }

  // =================================================
  // SW-420
  // =================================================

  int vibration =
    digitalRead(SW420_PIN);

  // IMPORTANT:
  // Your current module reports LOW during vibration.
  // Instead of keeping the LED ON continuously,
  // create a short vibration alert.

  if (vibration == LOW) {

    lastVibrationTime = millis();
  }

  bool sw420Detected =
    millis() - lastVibrationTime < vibrationDuration;

  // =================================================
  // MPU6500
  // =================================================

  bool mpuImpact = false;

  float totalAcceleration = 0;

  if (mpuWorking) {

    IMU.update();

    IMU.getAccel(&accelData);

    // ---------------------------------------------
    // Calculate total acceleration
    // ---------------------------------------------

    totalAcceleration =
      sqrt(
        accelData.accelX * accelData.accelX +
        accelData.accelY * accelData.accelY +
        accelData.accelZ * accelData.accelZ
      );

    // ---------------------------------------------
    // Calculate sudden acceleration change
    // ---------------------------------------------

    float accelerationChange =
      fabs(
        totalAcceleration -
        previousAcceleration
      );

    // ---------------------------------------------
    // Impact detection
    // ---------------------------------------------

    if (
      accelerationChange > impactChangeThreshold &&
      millis() - lastImpactTime > impactCooldown
    ) {

      mpuImpact = true;

      lastImpactTime =
        millis();
    }

    // ---------------------------------------------
    // Save current acceleration
    // ---------------------------------------------

    previousAcceleration =
      totalAcceleration;
  }

  // =================================================
  // FINAL IMPACT DETECTION
  // =================================================

  bool impactDanger = mpuImpact;

  // =================================================
  // OVERALL DANGER
  // =================================================

  bool danger =
    gasDanger ||
    temperatureDanger ||
    impactDanger;

  // =================================================
  // BUTTON
  // =================================================

  bool buttonState =
    digitalRead(BUTTON_PIN);

  if (
    buttonState == LOW &&
    lastButtonState == HIGH
  ) {

    buzzerEnabled =
      !buzzerEnabled;

    if (buzzerEnabled) {

      Serial.println("BUZZER: ON");

    } else {

      Serial.println("BUZZER: OFF");
    }

    delay(200);
  }

  lastButtonState =
    buttonState;

  // =================================================
  // RED LED = GAS
  // =================================================

  digitalWrite(
    RED_LED,
    gasDanger ? HIGH : LOW
  );

  // =================================================
  // YELLOW LED = TEMPERATURE
  // =================================================

  digitalWrite(
    YELLOW_LED,
    temperatureDanger ? HIGH : LOW
  );

  // =================================================
  // BLUE LED = IMPACT / VIBRATION
  // =================================================

  digitalWrite(
    BLUE_LED,
    impactDanger ? HIGH : LOW
  );

  // =================================================
  // BUZZER
  // =================================================

  if (
    danger &&
    buzzerEnabled
  ) {

    digitalWrite(
      BUZZER_PIN,
      HIGH
    );

  } else {

    digitalWrite(
      BUZZER_PIN,
      LOW
    );
  }

  // =================================================
  // SERIAL MONITOR
  // =================================================

  Serial.println("----------------------------");

  // =================================================
  // GAS
  // =================================================

  Serial.print("Gas: ");
  Serial.println(gasValue);

  // =================================================
  // TEMPERATURE
  // =================================================

  Serial.print("Temperature: ");

  if (isnan(temperature)) {

    Serial.println("Sensor Error");

  } else {

    Serial.print(temperature);
    Serial.println(" C");
  }

  // =================================================
  // SW-420
  // =================================================

  Serial.print("SW-420: ");

  if (sw420Detected) {

    Serial.println("VIBRATION");

  } else {

    Serial.println("NORMAL");
  }

  // =================================================
  // MPU
  // =================================================

  Serial.print("MPU X: ");
  Serial.print(accelData.accelX, 3);

  Serial.print("  Y: ");
  Serial.print(accelData.accelY, 3);

  Serial.print("  Z: ");
  Serial.println(accelData.accelZ, 3);

  Serial.print("Total Acceleration: ");
  Serial.print(totalAcceleration, 3);
  Serial.println(" G");

  // =================================================
  // BUZZER STATUS
  // =================================================

  Serial.print("Buzzer: ");

  if (buzzerEnabled) {

    Serial.println("ON");

  } else {

    Serial.println("OFF");
  }

  // =================================================
  // STATUS
  // =================================================

  if (danger) {

    Serial.println("STATUS: WARNING");

    if (gasDanger) {

      Serial.println(
        "RED LED: GAS/SMOKE DETECTED!"
      );
    }

    if (temperatureDanger) {

      Serial.println(
        "YELLOW LED: HIGH TEMPERATURE!"
      );
    }

    if (impactDanger) {

      Serial.println(
        "BLUE LED: IMPACT/VIBRATION DETECTED!"
      );
    }

  } else {

    Serial.println("STATUS: SAFE");
  }

  delay(300);
}