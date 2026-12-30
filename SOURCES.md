# Scientific Sources & Instrument Attribution

FocusDrive 2.0 is an experimental cognitive-training and performance-measurement application. It is **not** a medical device, is **not** FDA-cleared or CE-marked, and does **not** diagnose, screen, grade, or treat ADHD or any other condition.

## Referenced Paradigms & Research

1. **Continuous Performance Test (CPT) — Sustained Attention**
   - Rosvold, H. E., Mirsky, A. F., Sarason, I., Bransome, E. D., & Beck, L. H. (1956). *A continuous performance test of brain damage.* Journal of Consulting Psychology, 20(5), 343–350.
   - Conners, C. K. (2000). *Conners' Continuous Performance Test II (CPT II).* Multi-Health Systems.
   - **Limitations in FocusDrive 2.0:** Shortened mobile duration (36 scored trials), touch-screen latency variance, no clinical normative tables, and no equivalence claimed to Conners CPT or any clinical CPT.

2. **Go/No-Go — Inhibitory Control**
   - Logan, G. D., Cowan, W. B., & Davis, K. A. (1984). *On the ability to inhibit simple and choice reaction time responses.* Journal of Experimental Psychology: Human Perception and Performance, 10(2), 276–291.
   - Verbruggen, F., & Logan, G. D. (2008). *Automatic and controlled response inhibition: Associative learning in the go/no-go and stop-signal paradigms.* Journal of Experimental Psychology: General, 137(4), 649–672.
   - **Limitations:** Fixed 70/30 probability in Assessment Mode; touch response latency differs across Android refresh rates and input hardware.

3. **Eriksen Flanker — Selective Attention**
   - Eriksen, B. A., & Eriksen, C. W. (1974). *Effects of noise letters upon the identification of a target letter in a nonsearch task.* Perception & Psychophysics, 16(1), 143–149.
   - Zelazo, P. D., et al. (2013). *II. NIH Toolbox Cognition Battery (CB): Measuring executive function and attention.* Monographs of the Society for Research in Child Development, 78(4), 16–33.
   - **Limitations:** Original arrow-based mobile stimulus layout; does not reproduce NIH Toolbox artwork, scoring algorithms, or normative datasets.

4. **Task-Switching — Cognitive Flexibility**
   - Rogers, R. D., & Monsell, S. (1995). *Costs of a predictable switch between simple cognitive tasks.* Journal of Experimental Psychology: General, 124(2), 207–231.
   - Monsell, S. (2003). *Task switching.* Trends in Cognitive Sciences, 7(3), 134–140.
   - **Limitations:** Binary colour/shape rules with 2-choice touch buttons; switch cost reflects both cognitive reconfiguration and motor button mapping.

5. **Dual-Task Interference — Divided Attention**
   - Pashler, H. (1994). *Dual-task interference in simple tasks: Data and theory.* Psychological Bulletin, 116(2), 220–244.
   - Tombu, M., & Jolicœur, P. (2003). *A central capacity sharing model of dual-task performance.* Journal of Experimental Psychology: Human Perception and Performance, 29(1), 3–18.
   - **Limitations:** Smartphone tilt/touch steering introduces motor confounding; dual-task costs must be interpreted relative to matched single-task baselines.

6. **N-Back — Working Memory (Experimental Beta)**
   - Kirchner, W. K. (1958). *Age differences in short-term retention of rapidly changing information.* Journal of Experimental Psychology, 55(4), 352–358.
   - Jaeggi, S. M., et al. (2010). *The concurrent validity of the N-back task as a working memory measure.* Memory, 18(4), 394–412.
   - **Limitations:** Marked BETA in FocusDrive 2.0 and excluded from core assessment summaries until validated independently.

7. **Signal Detection Theory (d') & Log-Linear Correction**
   - Hautus, M. J. (1995). *Corrections for extreme proportions and their biasing effects on estimated values of d'.* Behavior Research Methods, Instruments, & Computers, 27(1), 46–51.
   - **Note:** FocusDrive uses `+0.5 / +1` log-linear correction and Acklam rational probit approximation strictly for descriptive task statistics.

## Copyright & Restricted Instruments

- **WHO ASRS v1.1 (Adult ADHD Self-Report Scale):** Developed by the World Health Organization, Kessler et al. (2005). FocusDrive 2.0 **does not** modify or embed the ASRS questionnaire text at this stage; future optional integration must preserve exact original wording, attribution, and reproduction terms.
- **TOVA (Test of Variables of Attention):** Proprietary commercial instrument. FocusDrive 2.0 **does not** reproduce TOVA stimuli, proprietary scoring weights, ACS norms, or clinical cut-offs. Any optional in-game `compositeZ` metric uses **only the user's own prior local game sessions** at the same level.
