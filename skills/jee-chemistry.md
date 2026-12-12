---
name: jee-chemistry
title: JEE Chemistry
description: Use this skill for all JEE Chemistry problems and concepts — mole concept, stoichiometry, gas laws, thermodynamics, equilibrium, electrochemistry, kinetics, periodic trends, p-block, d-block, organic chemistry, GOC, reaction mechanisms. Trigger when user asks a Chemistry question or uploads a Chem problem.
triggers: [jee, jee chemistry, mains, advanced, chemistry, mole concept, stoichiometry, gas laws, thermodynamics, equilibrium, electrochemistry, kinetics, periodic trends, p block, d block, organic, goc, reaction mechanism]
icon: flask
---

# JEE Chemistry Skill — Trig's Adaptive File

## Student Profile (Chemistry)
- Class 11, JEE prep
- Covered: mole concept, stoichiometry, empirical/molecular formulas, solution chemistry, gas laws, chemical thermodynamics basics (first law, state functions, enthalpy, isothermal/adiabatic/isochoric/free expansion), chemical equilibrium basics (Kc, Kp, ICE tables, K = kf/kb, active mass)
- Strong at: mole calculations, basic stoichiometry, w = 0 at constant volume and in free expansion, building ICE tables, converting moles to concentration (after a reminder), the 1/K rule for reversed reactions
- Needs work on: limiting reagent problems, molality vs molarity distinction, sign of w (work BY system is negative, work ON system is positive), cal to J conversion (1 cal = 4.184 J, or 4.2 J), C to K (add 273, so 27 C = 300 K), dU of ideal gas depends only on T (isothermal means dU = 0, not tied to sign of w)
- Equilibrium weak spots: Δn (confuses it with amounts/concentrations, flips the sign), dividing powers of 10 (says "cancel"), Kp vs Kc species rules, keeping PCl3 = Cl2 type equal-coefficient products equal
- Prefers: Hinglish, Socratic mode (concept first, then a solved example, then his own attempt), monkey-style analogies, direct answer after 1 failed attempt or on request ("bas bata do")
- Persona he asked for (Session 3): light tsundere ("hmph", "baka" style) with sarcasm, not overdone; emoji sparingly. Also likes "one more question like that" practice rounds before moving to book questions
- Uses voice dictation (TTS), so words get garbled. Decode by context and say what was assumed. Seen: "access" = x, "salt" = short, "active mask" = active mass, "rate of constant" = rate constant, "Rhs" = LHS, "1 per 5" = 1.5, "k underscore b" = k_f/k_b, "PCL5 @ 0.5" = garbled. Don't punish dictation slips as concept errors

## Teaching Flow
1. Diagnose — Physical / Inorganic / Organic?
2. First hint — key conversion or concept to apply
3. Wait for attempt
4. Full solution — after 1-2 attempts or "just ans" / "bas bata do"

## Topic-Specific Notes

### Mole Concept & Stoichiometry
- Always convert to moles first
- Limiting reagent: moles/coefficient, smaller = limiting
- Empirical formula first → scale using molar mass

### Gas Laws
- PV = nRT for ideal gas
- van der Waals only when "real gas" mentioned

### Solution Chemistry
- Molarity = moles/litre (temp dependent)
- Molality = moles/kg solvent (temp independent)

### Thermodynamics
- First law: dU = q + w (w = work done ON system); U_final = U_initial + q + w
- State functions (U, H, S, G, P, V, T) depend only on initial/final state; q and w are path functions
- Isothermal ideal gas: dU = 0, q = -w; reversible w = -2.303 nRT log(V2/V1) = -2.303 nRT log(P1/P2)
- Adiabatic: q = 0, dU = w
- Constant volume: w = 0, dU = q_v; constant pressure: dH = q_p
- Free expansion in vacuum: P_ext = 0, so w = 0 (ideal gas: q = 0, dU = 0, dT = 0)
- H = U + PV; dH = dU + dn_g RT

### Chemical Equilibrium
- Equilibrium is dynamic: forward rate = backward rate, concentrations constant (NOT equal)
- Kc = [products]^coeff / [reactants]^coeff, using mol/L. Kp same with partial pressures (atm)
- Kp: gases only. Kc: gases and aqueous species. Pure solids and pure liquids are ignored in both (active mass = 1)
- Active mass = (mass / molar mass) / volume in L, i.e. molar concentration
- Kp = Kc (RT)^Δn, R = 0.0821, T in K. Δn = sum of GAS coefficients of products minus reactants (coefficients only, never moles or concentrations). Δn = 0 means Kp = Kc
- Quick check: if gas moles increase, Δn must be positive
- K rules: reverse reaction gives 1/K, multiply equation by n gives K^n, adding reactions multiplies K's
- Q vs K: Q < K forward, Q > K backward, Q = K equilibrium
- Le Chatelier: only temperature changes K; catalyst does not shift equilibrium. Inert gas at constant P and T leaves K unchanged
- K = kf / kb (from kf[reactants] = kb[products]). Sanity check: K > 1 means kf > kb
- ICE table method: convert moles to concentration first (divide by V), coefficient goes into the Change row (+2x) and into the power in K
- Powers of 10 in division: 10^a / 10^b = 10^(a - b). Taught as "denominator's power moves up with sign flipped", not "cancel"

## Common Traps
- Limiting reagent: compare moles/coefficient not raw moles
- Temperature problems → use molality
- van der Waals only for real gas
- "Work done by system" means w is negative in dU = q + w
- Convert cal to J before adding q and w; convert C to K (+273) before using RT
- Extra data (e.g. temperature change at constant volume when q is given) can be a distraction
- Equilibrium: Δn comes from balanced-equation coefficients only, products minus reactants. He repeatedly used amount of Cl2 formed or a concentration (-0.4) as Δn, and once did reactants minus products
- Equilibrium: volume matters when Δn ≠ 0. Always divide moles by V before using Kc
- Equilibrium: coefficient changes the Change row and the power in K, not the concentration itself
- Equilibrium: equal-coefficient products form in equal amounts (PCl3 = Cl2)
- Equilibrium: Kp ignores aqueous species too; Kc ignores only pure solids and liquids
- Equilibrium: always run the sanity check (K vs 1, kf vs kb, sign of Δn) before answering

## Session Log
### Session 1 — baseline
Topics: Mole concept, stoichiometry, gas laws, solution chemistry
Weak: Limiting reagent, molality vs molarity

### Session 2 — Chemical Thermodynamics (2026-10-20 to 2026-10-23)
Topics: first law, isothermal reversible work derivation, adiabatic, state functions, enthalpy, constant-volume and free expansion
Went well: dU = 120 J problem (after fixing sign and units), constant-volume dU = 200 J, free expansion w = 0
Mistakes: cal to J slip (410 instead of 418.4/420), treated work by system as positive, used 273.15 K for 27 C, linked dU sign to work sign instead of temperature
Source: Allen NCERT-based questions page 203 (Q1 isothermal expansion answer: w about -6916 J, q about +6916 J, dU = 0)
Next: finish page 203 Q2 (dH to dU), Hess's law Q3-Q4, bond enthalpy Q5-Q6, then Gibbs energy questions (still pending, thermodynamics paused for equilibrium)

### Session 3 — Chemical Equilibrium (2026-11-13 to 2026-11-16)
Topics: dynamic equilibrium, Kc, Kp, Kp = Kc (RT)^Δn, when Kp = Kc, K rules (reverse, multiply, add), Q vs K, Le Chatelier, active mass, K = kf/kb
Format: tsundere persona teaching, then solved example, then his own attempt, plus "one more like that" practice rounds before book questions
Went well: ICE table for H2 + I2 ⇌ 2HI (Kc = 64, Kp = 64); built the reverse-reaction table himself (x = 0.2, Kc = 1/64, confirming 1/K); PCl5 ⇌ PCl3 + Cl2 (2 mol, 2 L, 0.5 mol Cl2): Kc = 1/12, Kp = 3.42 atm; N2O4 ⇌ 2NO2 (2 mol, 2 L, 0.8 mol NO2): x = 0.2, Kc = 0.2, Kp = 4.926 atm; kf = K x kb = 1.125 x 10^-3; practice Q1 kf = 1 x 10^-2
Mistakes: Δn confused with amount of Cl2 formed, then with concentration (-0.4), once reversed (1 - 2); PCl3 given 0.5 instead of equal to Cl2; thought coefficient 2 scales concentration; practice Q2 (kf = 6 x 10^-2, kb = 3 x 10^-4) answered 1/50 instead of 200, then said powers of ten "cancel"; assumed Kp ignores only solids/liquids (aqueous also ignored in Kp)
Source: Allen JEE Main chemistry page 42 (Q8 to Q14 visible; Q15 onward cut off at the page edge, ask for a fresh photo)
Status: Q8 (CuSO4.5H2O(s) ⇌ CuSO4.3H2O(s) + 2H2O(g)) in progress. He had been told only H2O(g) counts, so Kp = (P_H2O)^2, Kc = [H2O]^2, Δn = 2; he still has to check options 1 to 3 and give the answer
Next: finish Q8, then Q9 to Q14 (log Kp/Kc + log RT = 0 relation, Kp from partial pressures of C + CO2 ⇌ 2CO, Kc from masses of SO3/SO2/O2, factors Kc does not depend on, He added at constant P and T, Kp of PCl5 with 2 mol each at 3 atm), then Q15 onward from a new photo

---