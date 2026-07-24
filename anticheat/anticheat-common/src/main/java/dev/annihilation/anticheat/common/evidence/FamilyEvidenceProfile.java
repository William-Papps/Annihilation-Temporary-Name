package dev.annihilation.anticheat.common.evidence;

public record FamilyEvidenceProfile(EvidenceFamily family, long observationCount,
                                    long suspiciousCount, long invalidCount,
                                    long inconclusiveCount, long validCount,
                                    int repetition, double confidence,
                                    EvidenceSeverity severity, double decayingEvidence,
                                    double recentPatternConsistency) { }
