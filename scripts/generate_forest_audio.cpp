#include <algorithm>
#include <cmath>
#include <cstdint>
#include <filesystem>
#include <fstream>
#include <iostream>
#include <random>
#include <string>
#include <vector>

namespace {
constexpr std::uint32_t sampleRate = 48'000;
constexpr double pi = 3.14159265358979323846;

void writeU16(std::ofstream& file, std::uint16_t value) {
    file.put(static_cast<char>(value & 0xff));
    file.put(static_cast<char>((value >> 8) & 0xff));
}

void writeU32(std::ofstream& file, std::uint32_t value) {
    writeU16(file, static_cast<std::uint16_t>(value & 0xffff));
    writeU16(file, static_cast<std::uint16_t>((value >> 16) & 0xffff));
}

void writeHeader(std::ofstream& file, std::uint32_t frames) {
    const std::uint32_t dataSize = frames * 4;
    file.write("RIFF", 4);
    writeU32(file, dataSize + 36);
    file.write("WAVEfmt ", 8);
    writeU32(file, 16);
    writeU16(file, 1);
    writeU16(file, 2);
    writeU32(file, sampleRate);
    writeU32(file, sampleRate * 4);
    writeU16(file, 4);
    writeU16(file, 16);
    file.write("data", 4);
    writeU32(file, dataSize);
}

std::int16_t toPcm(double value) {
    value = std::clamp(value, -0.98, 0.98);
    return static_cast<std::int16_t>(value * 32767.0);
}

void writePcm(std::ofstream& file, std::int16_t left, std::int16_t right) {
    writeU16(file, static_cast<std::uint16_t>(left));
    writeU16(file, static_cast<std::uint16_t>(right));
}

struct Chirp {
    double start;
    double duration;
    double frequency;
    double sweep;
    double pan;
};

void generateAmbience(const std::filesystem::path& output) {
    constexpr std::uint32_t durationSeconds = 510;
    constexpr std::uint32_t frames = sampleRate * durationSeconds;
    constexpr std::uint32_t fadeFrames = sampleRate * 2;
    std::mt19937 random(0x4a554e47);
    std::uniform_real_distribution<double> noise(-1.0, 1.0);
    std::uniform_real_distribution<double> spacing(2.2, 5.8);
    std::uniform_real_distribution<double> duration(0.12, 0.42);
    std::uniform_real_distribution<double> frequency(1'650.0, 3'150.0);
    std::uniform_real_distribution<double> sweep(-1'900.0, 1'900.0);
    std::uniform_real_distribution<double> pan(-0.9, 0.9);

    std::vector<Chirp> chirps;
    for (double start = 3.0; start < durationSeconds - 3.0; start += spacing(random)) {
        chirps.push_back({start, duration(random), frequency(random), sweep(random), pan(random)});
    }

    std::filesystem::create_directories(output.parent_path());
    std::ofstream file(output, std::ios::binary);
    if (!file) throw std::runtime_error("Could not create " + output.string());
    writeHeader(file, frames);

    std::vector<std::int16_t> head(fadeFrames * 2);
    std::vector<std::int16_t> tail(fadeFrames * 2);
    std::vector<Chirp> active;
    std::size_t nextChirp = 0;
    double windLeft = 0;
    double windRight = 0;
    double streamLeft = 0;
    double streamRight = 0;
    std::uint32_t noiseState = 0x9e3779b9;
    for (std::uint32_t frame = 0; frame < frames; ++frame) {
        const double time = static_cast<double>(frame) / sampleRate;
        while (nextChirp < chirps.size() && chirps[nextChirp].start <= time) {
            active.push_back(chirps[nextChirp++]);
        }

        const double rawLeft = noise(random);
        const double rawRight = noise(random);
        windLeft = windLeft * 0.9987 + rawLeft * 0.0013;
        windRight = windRight * 0.9987 + rawRight * 0.0013;
        streamLeft = streamLeft * 0.94 + rawLeft * 0.06;
        streamRight = streamRight * 0.94 + rawRight * 0.06;
        const double breeze = 0.58 + 0.42 * std::sin(2.0 * pi * time / 23.0);
        double left = windLeft * breeze * 0.72 + (rawLeft - streamLeft) * 0.055;
        double right = windRight * breeze * 0.72 + (rawRight - streamRight) * 0.055;

        const double insectPulse = 0.5 + 0.5 * std::sin(2.0 * pi * time / 7.6);
        const double insects = std::sin(2.0 * pi * 2'780.0 * time) * insectPulse * 0.012;
        left += insects;
        right += std::sin(2.0 * pi * 2'845.0 * time + 0.4) * insectPulse * 0.011;

        for (auto chirp = active.begin(); chirp != active.end();) {
            const double elapsed = time - chirp->start;
            if (elapsed >= chirp->duration) {
                chirp = active.erase(chirp);
                continue;
            }
            const double envelope = std::pow(std::sin(pi * elapsed / chirp->duration), 2.0);
            const double phase = 2.0 * pi * (chirp->frequency * elapsed
                    + 0.5 * chirp->sweep * elapsed * elapsed / chirp->duration);
            const double call = std::sin(phase) * envelope * 0.105;
            left += call * (1.0 - chirp->pan) * 0.5;
            right += call * (1.0 + chirp->pan) * 0.5;
            ++chirp;
        }

        noiseState ^= noiseState << 13;
        noiseState ^= noiseState >> 17;
        noiseState ^= noiseState << 5;
        const double distantRumble = (static_cast<double>(noiseState) / 2'147'483'648.0 - 1.0)
                * 0.006 * (0.5 + 0.5 * std::sin(2.0 * pi * time / 31.0));
        left += distantRumble;
        right -= distantRumble * 0.7;

        const std::int16_t pcmLeft = toPcm(left);
        const std::int16_t pcmRight = toPcm(right);
        writePcm(file, pcmLeft, pcmRight);
        if (frame < fadeFrames) {
            head[frame * 2] = pcmLeft;
            head[frame * 2 + 1] = pcmRight;
        }
        if (frame >= frames - fadeFrames) {
            const std::uint32_t offset = (frame - (frames - fadeFrames)) * 2;
            tail[offset] = pcmLeft;
            tail[offset + 1] = pcmRight;
        }
    }

    file.seekp(44 + static_cast<std::streamoff>(frames - fadeFrames) * 4);
    for (std::uint32_t frame = 0; frame < fadeFrames; ++frame) {
        const double blend = static_cast<double>(frame + 1) / fadeFrames;
        for (int channel = 0; channel < 2; ++channel) {
            const std::size_t offset = frame * 2 + channel;
            const double mixed = tail[offset] * (1.0 - blend) + head[offset] * blend;
            writeU16(file, static_cast<std::uint16_t>(static_cast<std::int16_t>(mixed)));
        }
    }
}

void generateEffect(const std::filesystem::path& output, double seconds,
                    double startFrequency, double endFrequency, double volume) {
    const std::uint32_t frames = static_cast<std::uint32_t>(sampleRate * seconds);
    std::filesystem::create_directories(output.parent_path());
    std::ofstream file(output, std::ios::binary);
    if (!file) throw std::runtime_error("Could not create " + output.string());
    writeHeader(file, frames);
    for (std::uint32_t frame = 0; frame < frames; ++frame) {
        const double time = static_cast<double>(frame) / sampleRate;
        const double progress = time / seconds;
        const double envelope = std::pow(1.0 - progress, 2.0) * std::min(1.0, time * 90.0);
        const double frequency = startFrequency + (endFrequency - startFrequency) * progress;
        const double sample = std::sin(2.0 * pi * frequency * time) * envelope * volume;
        writePcm(file, toPcm(sample), toPcm(sample * 0.92));
    }
}
}

int main(int argc, char** argv) {
    try {
        const std::filesystem::path directory = argc > 1 ? argv[1] : "app/src/main/res/raw";
        generateAmbience(directory / "forest_ambience.wav");
        generateEffect(directory / "jump.wav", 0.42, 170.0, 620.0, 0.45);
        generateEffect(directory / "tag.wav", 0.62, 740.0, 1'180.0, 0.4);
        generateEffect(directory / "pickup.wav", 0.36, 1'080.0, 1'720.0, 0.3);
    } catch (const std::exception& error) {
        std::cerr << "Audio asset generation failed: " << error.what() << '\n';
        return 1;
    }
}
