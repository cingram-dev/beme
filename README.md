# BeMe (Beautiful Me) ✨
> Haute Beauty Artistry & Curated Luxury Showcase

BeMe is a next-generation luxury beauty and high-fashion editorial showcase built with **Kotlin Multiplatform (KMP)** and **Jetpack Compose**. It bridges verified celebrity makeup artists, luxury beauty creators, and makeup enthusiasts into an interactive editorial platform.

---

## 🌟 Key Features

- **Pristine Editorial Photography & Interactive Hotspot Pins**:
  - High-resolution, magazine-grade beauty photography without baked-in markers.
  - Dynamic, responsive facial hotspot pins (`PulsingProductPin`) with single-tap visibility toggle (`🏷️ / 👁️`).
  - Interactive product drawers with formulation details, retail pricing, and direct retailer links.
- **Creator Tier Progression System**:
  - Balanced multi-tier creator recognition (Radiance Member → Luxe Stylist → Haute Creator → Editorial Icon → Couture Legend).
  - Live milestone progress calculation based on followers and total post engagement.
- **Direct Messaging & Consultations**:
  - Dedicated client consultation threads with unclipped input experience.
  - Support for text, high-res look photo attachments, and video swatches with playback overlay and duration badges.
- **Personal Editorial Portfolio**:
  - In-app look management with scrollable gallery, real-time title/caption editing, and deletion confirmation.
- **Comments & Community**:
  - Interactive bottom sheet with like-sorted comments and verified MUA badges.
- **Luxury Haute Design System**:
  - Luminescent warm neutral aesthetics (`#F9F6F0` Alabaster canvas, `#B5935A` Champagne Gold accent, `#1C1917` Caviar Obsidian).

---

## 🏗️ Architecture & Tech Stack

- **Shared Core (`shared/`)**: Kotlin Multiplatform (KMP), Coroutines, StateFlow, Repository Pattern.
- **Android Client (`androidApp/`)**: Jetpack Compose, Material 3, Coil 2, Android Window Insets, edge-to-edge layout.
- **Authentication**: Android Native Google Account Chooser & session persistence.
- **Distribution**: Automated distribution via Firebase App Distribution.

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug or newer
- JDK 17 or higher
- Android SDK 35/36

### Build & Run
```bash
# Clone the repository
git clone https://github.com/cingram-dev/beme.git
cd beme

# Build debug APK
./gradlew :androidApp:assembleDebug

# Install on connected device or emulator
./gradlew :androidApp:installDebug
```

---

## 📄 License
All rights reserved © 2026 BeMe Beauty Collective.
