#include "AudioScannerDsp.h"

#include <algorithm>
#include <array>
#include <cmath>
#include <numeric>
#include <utility>

namespace surdoplay {

namespace {

constexpr float kPi = 3.14159265358979323846f;
constexpr int32_t kNumPitches = 88;
constexpr int32_t kMidiOffset = 21; // A0 .. C8

struct Biquad {
    float b0 = 1.0f, b1 = 0.0f, b2 = 0.0f;
    float a1 = 0.0f, a2 = 0.0f;
    float x1 = 0.0f, x2 = 0.0f;
    float y1 = 0.0f, y2 = 0.0f;

    float process(float x) {
        float y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
        x2 = x1;
        x1 = x;
        y2 = y1;
        y1 = y;
        return y;
    }
};

Biquad makeButterworthHpf(float cutoffHz, float sampleRate) {
    Biquad f;
    float w0 = 2.0f * kPi * cutoffHz / sampleRate;
    float cosW0 = std::cos(w0);
    float sinW0 = std::sin(w0);
    float alpha = sinW0 / (2.0f * 0.70710678f);
    float a0 = 1.0f + alpha;
    float invA0 = 1.0f / a0;
    f.b0 = ((1.0f + cosW0) * 0.5f) * invA0;
    f.b1 = (-(1.0f + cosW0)) * invA0;
    f.b2 = ((1.0f + cosW0) * 0.5f) * invA0;
    f.a1 = (-2.0f * cosW0) * invA0;
    f.a2 = (1.0f - alpha) * invA0;
    return f;
}

Biquad makeButterworthLpf(float cutoffHz, float sampleRate) {
    Biquad f;
    float w0 = 2.0f * kPi * cutoffHz / sampleRate;
    float cosW0 = std::cos(w0);
    float sinW0 = std::sin(w0);
    float alpha = sinW0 / (2.0f * 0.70710678f);
    float a0 = 1.0f + alpha;
    float invA0 = 1.0f / a0;
    f.b0 = ((1.0f - cosW0) * 0.5f) * invA0;
    f.b1 = (1.0f - cosW0) * invA0;
    f.b2 = ((1.0f - cosW0) * 0.5f) * invA0;
    f.a1 = (-2.0f * cosW0) * invA0;
    f.a2 = (1.0f - alpha) * invA0;
    return f;
}

// Krumhansl-Schmuckler tonal key profiles
constexpr std::array<float, 12> kMajorProfile = {
    6.35f, 2.23f, 3.48f, 2.33f, 4.38f, 4.09f, 2.52f, 5.19f, 2.39f, 3.66f, 2.29f, 2.88f
};
constexpr std::array<float, 12> kMinorProfile = {
    6.33f, 2.68f, 3.52f, 5.38f, 2.60f, 3.53f, 2.54f, 4.75f, 3.98f, 2.69f, 3.34f, 3.17f
};

float pearsonCorrelation(const std::array<float, 12>& hist, const std::array<float, 12>& profile, int32_t root) {
    float meanH = 0.0f, meanP = 0.0f;
    for (int i = 0; i < 12; ++i) {
        meanH += hist[(i + root) % 12];
        meanP += profile[i];
    }
    meanH /= 12.0f;
    meanP /= 12.0f;

    float num = 0.0f, denH = 0.0f, denP = 0.0f;
    for (int i = 0; i < 12; ++i) {
        float dh = hist[(i + root) % 12] - meanH;
        float dp = profile[i] - meanP;
        num += dh * dp;
        denH += dh * dh;
        denP += dp * dp;
    }
    float den = std::sqrt(denH * denP);
    return (den > 1e-6f) ? (num / den) : 0.0f;
}

struct ChordTemplate {
    int32_t root;
    int32_t quality; // 0=Maj, 1=Min, 2=7, 3=Maj7, 4=m7
    std::array<float, 12> weights;
    float norm;
};

std::vector<ChordTemplate> buildChordTemplates() {
    static const std::array<std::vector<std::pair<int32_t, float>>, 5> kQualities = {{
        {{0, 1.00f}, {4, 0.88f}, {7, 0.85f}},                       // 0: Major
        {{0, 1.00f}, {3, 0.88f}, {7, 0.85f}},                       // 1: Minor
        {{0, 1.00f}, {4, 0.82f}, {7, 0.78f}, {10, 0.72f}},          // 2: Dominant 7
        {{0, 1.00f}, {4, 0.82f}, {7, 0.78f}, {11, 0.72f}},          // 3: Maj7
        {{0, 1.00f}, {3, 0.82f}, {7, 0.78f}, {10, 0.72f}}           // 4: m7
    }};

    std::vector<ChordTemplate> templates;
    templates.reserve(60);
    for (int32_t r = 0; r < 12; ++r) {
        for (int32_t q = 0; q < 5; ++q) {
            ChordTemplate t{};
            t.root = r;
            t.quality = q;
            t.weights.fill(0.0f);
            float sq = 0.0f;
            for (const auto& [iv, w] : kQualities[q]) {
                t.weights[(r + iv) % 12] = w;
                sq += w * w;
            }
            t.norm = std::sqrt(sq);
            templates.push_back(t);
        }
    }
    return templates;
}

bool isChordDiatonic(int32_t root, int32_t quality, int32_t keyRoot, int32_t keyIsMinor) {
    static constexpr std::array<int32_t, 7> kMajScale = {0, 2, 4, 5, 7, 9, 11};
    static constexpr std::array<int32_t, 7> kMinScale = {0, 2, 3, 5, 7, 8, 10};
    const auto& scale = keyIsMinor ? kMinScale : kMajScale;

    auto inScale = [&](int32_t pc) {
        int32_t rel = (pc - keyRoot + 12) % 12;
        for (int32_t s : scale) if (s == rel) return true;
        return false;
    };

    int32_t third = (quality == 1 || quality == 4) ? 3 : 4;
    return inScale(root) && inScale((root + third) % 12) && inScale((root + 7) % 12);
}

int32_t estimateBpm(const float* onsets, int32_t numFrames, float frameDurationMs) {
    if (numFrames < 64 || frameDurationMs <= 0.1f) return 100;

    // Log-compressed onset flux prevents heavy downbeat chords from drowning out beats
    std::vector<float> flux(numFrames, 0.0f);
    double sumFlux = 0.0;
    for (int32_t t = 0; t < numFrames; ++t) {
        const float* row = onsets + t * kNumPitches;
        float e = 0.0f;
        for (int32_t p = 0; p < kNumPitches; ++p) {
            if (row[p] > 0.15f) e += row[p];
        }
        float compressed = std::log1p(e * 3.0f);
        flux[t] = compressed;
        sumFlux += compressed;
    }
    float meanFlux = static_cast<float>(sumFlux / numFrames);
    for (float& v : flux) v -= meanFlux;

    auto autocorrelation = [&](int32_t lag) -> double {
        if (lag <= 0 || lag >= numFrames - 8) return 0.0;
        double corr = 0.0;
        int32_t count = numFrames - lag;
        for (int32_t t = 0; t < count; ++t) {
            corr += static_cast<double>(flux[t]) * static_cast<double>(flux[t + lag]);
        }
        return corr / static_cast<double>(count);
    };

    // Search lags from 60 BPM to 180 BPM with harmonic comb + perceptual prior around 112 BPM
    int32_t minLag = std::max(1, static_cast<int32_t>(std::round(60000.0f / (180.0f * frameDurationMs))));
    int32_t maxLag = std::min(numFrames / 2, static_cast<int32_t>(std::round(60000.0f / (60.0f * frameDurationMs))));
    if (maxLag <= minLag) return 100;

    int32_t bestLag = (minLag + maxLag) / 2;
    double bestScore = -1e18;

    for (int32_t lag = minLag; lag <= maxLag; ++lag) {
        double comb = autocorrelation(lag) +
                      0.50 * autocorrelation(lag * 2) +
                      0.25 * autocorrelation(lag * 3);
        float candidateBpm = 60000.0f / (static_cast<float>(lag) * frameDurationMs);
        float logDist = std::log2(candidateBpm / 112.0f);
        double prior = std::exp(-0.5 * static_cast<double>(logDist * logDist) / (0.55 * 0.55));
        double score = comb * (0.45 + 0.55 * prior);
        if (score > bestScore) {
            bestScore = score;
            bestLag = lag;
        }
    }

    int32_t bpm = static_cast<int32_t>(std::round(60000.0f / (static_cast<float>(bestLag) * frameDurationMs)));
    return std::clamp(bpm, 60, 180);
}

} // namespace

void AudioScannerDsp::preprocessAudio(float* samples, int32_t length, float sampleRate) {
    if (!samples || length <= 0) return;
    if (sampleRate < 8000.0f) sampleRate = 22050.0f;

    // 0. Remove global DC offset first so HPF has zero t=0 step-response spike
    double dcSum = 0.0;
    for (int32_t i = 0; i < length; ++i) {
        dcSum += static_cast<double>(samples[i]);
    }
    float dcMean = static_cast<float>(dcSum / static_cast<double>(length));

    // 1. Tightened melodic bandpass: 80 Hz HPF (sub-bass/kick) + 2800 Hz LPF (hi-hat/noise hiss)
    Biquad hpf = makeButterworthHpf(80.0f, sampleRate);
    Biquad lpf = makeButterworthLpf(2800.0f, sampleRate);

    // 2. Gentle transient/percussion suppression via fast (4 ms) vs slow (38 ms) envelope followers
    const float alphaFast = 1.0f - std::exp(-1.0f / (0.004f * sampleRate));
    const float alphaSlow = 1.0f - std::exp(-1.0f / (0.038f * sampleRate));
    const float alphaAttack = 1.0f - std::exp(-1.0f / (0.0025f * sampleRate));
    const float alphaRelease = 1.0f - std::exp(-1.0f / (0.025f * sampleRate));
    float fastEnv = 0.0f;
    float slowEnv = 0.0f;
    float transientGain = 1.0f;

    double sumSq = 0.0;
    float peak = 0.0f;

    for (int32_t i = 0; i < length; ++i) {
        float y = lpf.process(hpf.process(samples[i] - dcMean));
        float absY = std::fabs(y);

        fastEnv += alphaFast * (absY - fastEnv);
        slowEnv += alphaSlow * (absY - slowEnv);

        float targetGain = 1.0f;
        if (fastEnv > 0.045f && fastEnv > slowEnv * 2.25f) {
            float excess = fastEnv / (slowEnv * 2.25f + 1e-5f);
            targetGain = std::clamp(1.0f / std::sqrt(excess), 0.42f, 1.0f);
        }
        float gainCoeff = (targetGain < transientGain) ? alphaAttack : alphaRelease;
        transientGain += gainCoeff * (targetGain - transientGain);

        y *= transientGain;
        samples[i] = y;
        sumSq += static_cast<double>(y) * static_cast<double>(y);
        float a = std::fabs(y);
        if (a > peak) peak = a;
    }

    // 3. RMS + Peak Normalization (target RMS = 0.18, peak ceiling = 0.95)
    float rms = static_cast<float>(std::sqrt(sumSq / static_cast<double>(length)));
    if (rms > 1e-5f && peak > 1e-5f) {
        float targetGain = 0.18f / rms;
        float maxSafeGain = 0.95f / peak;
        float gain = std::min(targetGain, maxSafeGain);
        gain = std::clamp(gain, 0.25f, 12.0f);
        for (int32_t i = 0; i < length; ++i) {
            samples[i] = std::clamp(samples[i] * gain, -0.98f, 0.98f);
        }
    }
}

ScanPostProcessResult AudioScannerDsp::postprocessActivations(
    const float* onsets,
    const float* frames,
    int32_t numFrames,
    float frameDurationMs
) {
    ScanPostProcessResult result;
    if (!onsets || !frames || numFrames <= 2 || frameDurationMs <= 0.1f) {
        return result;
    }

    // 1. Estimate BPM from onset activation flux autocorrelation
    result.bpm = estimateBpm(onsets, numFrames, frameDurationMs);

    // 2. Polyphonic Note Extraction with raised thresholds to reject faint reverb bleed & vibrato artifacts
    constexpr float kOnsetThresh = 0.54f;
    constexpr float kFrameThresh = 0.36f;
    constexpr float kMinDurationMs = 100.0f;
    constexpr float kMinConfidence = 0.38f;

    std::vector<TranscribedNote> rawNotes;
    rawNotes.reserve(static_cast<size_t>(numFrames / 2));

    for (int32_t p = 0; p < kNumPitches; ++p) {
        int32_t t = 1;
        while (t < numFrames - 1) {
            float oPrev = onsets[(t - 1) * kNumPitches + p];
            float oCurr = onsets[t * kNumPitches + p];
            float oNext = onsets[(t + 1) * kNumPitches + p];
            float fPrev = frames[(t - 1) * kNumPitches + p];
            float fCurr = frames[t * kNumPitches + p];

            // Combine explicit Basic Pitch onset with steep positive frame energy jump
            float inferredJump = std::max(0.0f, fCurr - fPrev) * 0.78f;
            float effOnset = std::max(oCurr, inferredJump);

            bool isPeak = (effOnset >= kOnsetThresh) && (oCurr >= oPrev - 0.02f) && (oCurr >= oNext - 0.02f);
            if (!isPeak) {
                t++;
                continue;
            }

            // Trace sustained note frames forward
            int32_t startFrame = t;
            int32_t endFrame = t + 1;
            int32_t dipCount = 0;
            float confSum = std::max(oCurr, fCurr);
            int32_t confCount = 1;

            while (endFrame < numFrames) {
                float fVal = frames[endFrame * kNumPitches + p];
                float oVal = onsets[endFrame * kNumPitches + p];
                // Stop if a new strong re-articulation onset occurs after >= 6 frames
                if (endFrame > startFrame + 6 && oVal >= kOnsetThresh + 0.08f &&
                    oVal >= onsets[(endFrame - 1) * kNumPitches + p]) {
                    break;
                }
                if (fVal >= kFrameThresh) {
                    dipCount = 0;
                    confSum += fVal;
                    confCount++;
                } else {
                    dipCount++;
                    if (dipCount > 2) {
                        endFrame -= (dipCount - 1);
                        break;
                    }
                }
                endFrame++;
            }

            float durationMs = static_cast<float>(endFrame - startFrame) * frameDurationMs;
            float meanConf = confSum / static_cast<float>(std::max(1, confCount));

            if (durationMs >= kMinDurationMs && meanConf >= kMinConfidence) {
                rawNotes.push_back({
                    p + kMidiOffset,
                    static_cast<float>(startFrame) * frameDurationMs,
                    durationMs,
                    std::clamp(meanConf, 0.0f, 1.0f)
                });
            }
            t = std::max(t + 1, endFrame);
        }
    }

    // Sort by start time, then highest confidence first
    std::sort(rawNotes.begin(), rawNotes.end(), [](const TranscribedNote& a, const TranscribedNote& b) {
        if (std::fabs(a.startTimeMs - b.startTimeMs) > 1.0f) return a.startTimeMs < b.startTimeMs;
        return a.confidence > b.confidence;
    });

    // Limit instantaneous polyphony to max 6 strongest notes per 60 ms slice to suppress percussion bleed
    std::vector<TranscribedNote> cleanNotes;
    cleanNotes.reserve(rawNotes.size());
    for (const auto& n : rawNotes) {
        int32_t concurrent = 0;
        for (auto it = cleanNotes.rbegin(); it != cleanNotes.rend(); ++it) {
            if (n.startTimeMs - it->startTimeMs > 60.0f) break;
            concurrent++;
        }
        if (concurrent < 6) {
            cleanNotes.push_back(n);
        }
    }
    result.notes = std::move(cleanNotes);

    // 3. Musical Key Detection (Krumhansl-Schmuckler across 12 pitch classes)
    std::array<float, 12> keyHist{};
    keyHist.fill(0.0f);
    for (const auto& n : result.notes) {
        int32_t pc = ((n.midi % 12) + 12) % 12;
        float weight = (n.durationMs / 1000.0f) * n.confidence * (n.midi < 60 ? 1.25f : 1.0f);
        keyHist[pc] += weight;
    }

    float bestKeyScore = -2.0f;
    for (int32_t r = 0; r < 12; ++r) {
        float majScore = pearsonCorrelation(keyHist, kMajorProfile, r);
        if (majScore > bestKeyScore) {
            bestKeyScore = majScore;
            result.keyRoot = r;
            result.keyIsMinor = 0;
        }
        float minScore = pearsonCorrelation(keyHist, kMinorProfile, r);
        if (minScore > bestKeyScore) {
            bestKeyScore = minScore;
            result.keyRoot = r;
            result.keyIsMinor = 1;
        }
    }

    // 4. Beat-Synchronous Weighted Chromagram + Chord Templates + Hysteresis Smoothing
    float totalDurationMs = static_cast<float>(numFrames) * frameDurationMs;
    float beatMs = 60000.0f / static_cast<float>(result.bpm);
    // Adaptive harmonic window (~630..1260 ms): 1 beat on slow ballads, 2 beats on upbeat songs
    float chordGridMs = (result.bpm < 95) ? beatMs : (beatMs * 2.0f);
    int32_t numWindows = std::max(1, static_cast<int32_t>(std::ceil(totalDurationMs / chordGridMs)));

    const auto templates = buildChordTemplates();
    int32_t prevTemplateIdx = -1;

    for (int32_t w = 0; w < numWindows; ++w) {
        float wStart = w * chordGridMs;
        float wEnd = std::min(totalDurationMs, (w + 1) * chordGridMs);

        std::array<float, 12> chroma{};
        chroma.fill(0.0f);

        for (const auto& n : result.notes) {
            float nEnd = n.startTimeMs + n.durationMs;
            float overlap = std::min(wEnd, nEnd) - std::max(wStart, n.startTimeMs);
            if (overlap > 10.0f) {
                int32_t pc = ((n.midi % 12) + 12) % 12;
                float bassBoost = (n.midi < 60) ? 1.35f : 1.0f;
                chroma[pc] += (overlap / chordGridMs) * n.confidence * bassBoost;
            }
        }

        float chromaNormSq = 0.0f;
        float chromaSum = 0.0f;
        for (float c : chroma) {
            chromaNormSq += c * c;
            chromaSum += c;
        }

        if (chromaNormSq < 1e-4f) {
            // Keep previous chord across brief musical rests
            if (!result.chords.empty()) {
                result.chords.back().endTimeMs = wEnd;
            }
            continue;
        }
        float chromaNorm = std::sqrt(chromaNormSq);

        int32_t bestIdx = 0;
        float bestScore = -1e9f;
        float prevScore = -1e9f;

        for (int32_t idx = 0; idx < static_cast<int32_t>(templates.size()); ++idx) {
            const auto& tmpl = templates[idx];
            float dot = 0.0f;
            float nonChordEnergy = 0.0f;
            for (int i = 0; i < 12; ++i) {
                if (tmpl.weights[i] > 0.0f) {
                    dot += chroma[i] * tmpl.weights[i];
                } else {
                    nonChordEnergy += chroma[i];
                }
            }
            float cosine = dot / (chromaNorm * tmpl.norm);
            float nonChordPenalty = (chromaSum > 1e-5f) ? (0.18f * (nonChordEnergy / chromaSum)) : 0.0f;
            float diatonicBonus = isChordDiatonic(tmpl.root, tmpl.quality, result.keyRoot, result.keyIsMinor) ? 0.06f : 0.0f;
            // Slight preference for crisp triads unless 7th tone is clearly audible
            float triadBias = (tmpl.quality <= 1) ? 0.03f : 0.0f;
            float score = cosine - nonChordPenalty + diatonicBonus + triadBias;

            if (idx == prevTemplateIdx) prevScore = score;
            if (score > bestScore) {
                bestScore = score;
                bestIdx = idx;
            }
        }

        // Hysteresis smoothing: require a clear +0.09 margin before switching chord badge
        int32_t chosenIdx = bestIdx;
        if (prevTemplateIdx >= 0 && bestIdx != prevTemplateIdx) {
            if (prevScore > 0.20f && (bestScore - prevScore) < 0.09f) {
                chosenIdx = prevTemplateIdx;
            }
        }
        prevTemplateIdx = chosenIdx;

        const auto& chosen = templates[chosenIdx];
        if (!result.chords.empty() &&
            result.chords.back().root == chosen.root &&
            result.chords.back().quality == chosen.quality) {
            result.chords.back().endTimeMs = wEnd;
        } else {
            result.chords.push_back({wStart, wEnd, chosen.root, chosen.quality});
        }
    }

    return result;
}

} // namespace surdoplay
