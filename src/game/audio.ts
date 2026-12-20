/**
 * Zero-dependency Web Audio API procedural sound engine for FocusDrive.
 * All audio cues are synthesized locally and work offline.
 */
class FocusAudio {
  private ctx: AudioContext | null = null;
  private enabled = true;

  public setEnabled(enabled: boolean) {
    this.enabled = enabled;
  }

  public unlock() {
    if (typeof window === 'undefined') return;
    if (!this.ctx) {
      const AudioCtx =
        window.AudioContext ||
        (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
      if (AudioCtx) {
        this.ctx = new AudioCtx();
      }
    }
    if (this.ctx && this.ctx.state === 'suspended') {
      this.ctx.resume().catch(() => {});
    }
  }

  private tone(
    freqStart: number,
    freqEnd: number,
    durationSec: number,
    type: OscillatorType,
    volume: number,
    delaySec = 0
  ) {
    if (!this.enabled || !this.ctx || this.ctx.state !== 'running') return;
    const now = this.ctx.currentTime + delaySec;
    const osc = this.ctx.createOscillator();
    const gain = this.ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freqStart, now);
    if (freqEnd !== freqStart) {
      osc.frequency.exponentialRampToValueAtTime(Math.max(40, freqEnd), now + durationSec);
    }
    gain.gain.setValueAtTime(0.0001, now);
    gain.gain.linearRampToValueAtTime(volume, now + 0.012);
    gain.gain.exponentialRampToValueAtTime(0.0001, now + durationSec);
    osc.connect(gain);
    gain.connect(this.ctx.destination);
    osc.start(now);
    osc.stop(now + durationSec + 0.02);
  }

  public playTargetHit(streak = 0) {
    const pitchLift = Math.min(180, streak * 14);
    this.tone(520 + pitchLift, 780 + pitchLift, 0.14, 'triangle', 0.13);
    this.tone(780 + pitchLift, 1040 + pitchLift, 0.16, 'sine', 0.08, 0.04);
  }

  public playTapHit() {
    this.tone(660, 1120, 0.12, 'sine', 0.12);
  }

  public playFalseAlarm() {
    this.tone(240, 165, 0.18, 'sawtooth', 0.08);
  }

  public playNoGoError() {
    this.tone(210, 110, 0.24, 'square', 0.08);
    this.tone(175, 95, 0.22, 'sawtooth', 0.06, 0.06);
  }

  public playCollision() {
    this.tone(130, 48, 0.28, 'sawtooth', 0.14);
    this.tone(90, 42, 0.22, 'triangle', 0.12, 0.02);
  }

  public playSteer() {
    this.tone(260, 320, 0.05, 'sine', 0.04);
  }

  public playRuleSwitch() {
    this.tone(440, 554, 0.14, 'triangle', 0.11);
    this.tone(554, 659, 0.18, 'triangle', 0.11, 0.09);
    this.tone(659, 880, 0.22, 'sine', 0.09, 0.18);
  }

  public playPromptAppear(isNoGo: boolean) {
    if (isNoGo) {
      this.tone(330, 290, 0.09, 'square', 0.04);
    } else {
      this.tone(740, 880, 0.08, 'sine', 0.06);
    }
  }

  public playSessionComplete() {
    this.tone(440, 440, 0.16, 'triangle', 0.1, 0);
    this.tone(554, 554, 0.16, 'triangle', 0.1, 0.1);
    this.tone(659, 659, 0.22, 'triangle', 0.11, 0.2);
    this.tone(880, 880, 0.42, 'sine', 0.11, 0.32);
  }
}

export const focusAudio = new FocusAudio();

export function triggerHaptic(pattern: number | number[], enabled: boolean) {
  if (!enabled || typeof navigator === 'undefined') return;
  try {
    if (typeof navigator.vibrate === 'function') {
      navigator.vibrate(pattern);
    }
  } catch {
    // Ignore unsupported environments
  }
}
