# 🤖 Robo Controller — Android App

An Android application that lets you control a robot either **manually** via on-screen buttons or **autonomously** by having the robot follow a person detected through the phone's camera.

---

## 📋 Table of Contents

- [Overview](#overview)
- [The Robot](#the-robot)
- [Modes](#modes)
- [How Automatic Mode Works](#how-automatic-mode-works)
- [Direction Logic](#direction-logic)
- [Network Communication](#network-communication)
- [Tech Stack](#tech-stack)
- [Requirements](#requirements)
- [Build & Run](#build--run)

---

## Overview

![App and Robot Overview](images/overview_diagram.png)

The app connects to a robot over Wi-Fi and sends movement commands (`forward`, `backward`, `left`, `right`, `stop`). It has two modes — a simple manual D-pad controller, and a fully autonomous AI-powered person-following mode.

---

## The Robot

| | | |
|:---:|:---:|:---:|
| ![Robot front view](images/robot_1.png) | ![Robot top view](images/robot_2.png) | ![Robot side view](images/robot_3.png) |
| Front view — phone mounted | Top view — Raspberry Pi & wiring | Side view — full chassis |

---

## Modes

### 🕹️ Manual Mode
A straightforward D-pad interface. Tap **Forward**, **Backward**, or **Stop** to send those commands immediately. Hold **Left** or **Right** to turn — releasing snaps back to the last direction.

### 🤖 Automatic Mode
The robot follows a person autonomously. The phone's front camera continuously analyses the scene, detects people using on-device AI, and sends the appropriate movement command to the robot in real time — no human input needed.

---

## How Automatic Mode Works

![Automatic Mode Pipeline](images/automatic_mode_pipeline.png)

1. **Camera Capture** — The front camera streams live frames to the app.
2. **AI Segmentation** — An on-device AI model (ML Kit Selfie Segmenter) analyses each frame and identifies which pixels belong to a person.
3. **Person Separation** — When multiple people are visible, the app separates them into individual blobs and filters out noise.
4. **Identity Tracking** — Each detected person is assigned a persistent ID across frames, based on the colour of their clothing, so the robot doesn't get confused when people move or overlap.
5. **Position Smoothing** — A Kalman filter smooths the tracked position between full AI inference frames, keeping the robot's motion fluid and reducing jitter.
6. **Direction Decision** — The person's position on screen determines what command to send (see [Direction Logic](#direction-logic) below).
7. **Command Sent** — The command is sent to the robot over Wi-Fi via HTTP.

> **Performance note:** Full AI inference runs on every 5th camera frame. On the other frames, the app uses the Kalman filter to predict the person's position — this keeps the control loop fast without burning CPU/GPU on every frame.

---

## Direction Logic

![Robot Command Zones](images/robot_command_zones.png)

The phone screen is treated as a coordinate space. The robot's target person's position on screen determines the command:

| Person's screen position | Robot command |
|---|---|
| Centred and close enough | **Stop** |
| Left of centre | **Turn Left** |
| Right of centre | **Turn Right** |
| Centred but too far | **Move Forward** |

If multiple people are visible, the robot follows the person it was already tracking. If no previous target exists, it picks the largest (closest) person.

---

## Network Communication

The app communicates with an HTTP server running on the robot. Commands are sent as simple JSON `POST` requests over the local Wi-Fi network:

```
POST http://<robot-ip>:5000/control
{ "command": "forward" }
```

The robot's IP address is configured inside the app. Both the phone and the robot must be on the same Wi-Fi network.

---

## Tech Stack

| Area | Technology |
|---|---|
| UI | Jetpack Compose (Material3) |
| Camera | CameraX |
| Person detection | ML Kit Selfie Segmentation |
| Position smoothing | OpenCV Kalman Filter |
| Network | Retrofit (HTTP/JSON) |
| Async | Kotlin Coroutines |

---

## Requirements

- Android 7.0 (API 24) or higher
- Physical Android device with a front camera
- Robot running an HTTP command server on the same Wi-Fi network

---

## Build & Run

```bash
# Clone the repo
git clone <repo-url>
cd person-followin-robo/robo_controller_android_app

# Build and install (with a device connected)
./gradlew installDebug
```

Open the app, grant camera permission, and use **Manual Mode** to test connectivity or switch to **Automatic Mode** to start person-following.