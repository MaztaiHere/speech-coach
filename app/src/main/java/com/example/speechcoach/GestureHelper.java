package com.example.speechcoach;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import java.util.List;

public class GestureHelper {

    public enum SpeakerGesture {
        OPEN_HANDS,      // Good
        CLOSED_FIST,     // Warning
        POINTING,        // Warning
        UNKNOWN          // Neutral
    }

    public static SpeakerGesture classifyGesture(List<NormalizedLandmark> landmarks) {
        if (landmarks == null || landmarks.isEmpty()) return SpeakerGesture.UNKNOWN;

        // Landmark 0 is the WRIST. We measure everything relative to it.
        NormalizedLandmark wrist = landmarks.get(0);

        // Check if each finger is "Curled" (Tip is closer to wrist than the knuckle is)
        boolean isIndexCurled = isCurled(wrist, landmarks.get(8), landmarks.get(5));   // 8=Tip, 5=MCP (Base Knuckle)
        boolean isMiddleCurled = isCurled(wrist, landmarks.get(12), landmarks.get(9)); // 12=Tip, 9=MCP
        boolean isRingCurled = isCurled(wrist, landmarks.get(16), landmarks.get(13));  // 16=Tip, 13=MCP
        boolean isPinkyCurled = isCurled(wrist, landmarks.get(20), landmarks.get(17)); // 20=Tip, 17=MCP

        // --- CLASSIFICATION LOGIC ---

        // 1. CLOSED FIST: All fingers are curled in
        if (isIndexCurled && isMiddleCurled && isRingCurled && isPinkyCurled) {
            return SpeakerGesture.CLOSED_FIST;
        }

        // 2. OPEN HANDS: No fingers are curled (All extended)
        if (!isIndexCurled && !isMiddleCurled && !isRingCurled && !isPinkyCurled) {
            return SpeakerGesture.OPEN_HANDS;
        }

        // 3. POINTING: Index is EXTENDED (Not curled), but others are curled
        // We allow Middle to be slightly loose, but Ring and Pinky must be curled
        if (!isIndexCurled && isRingCurled && isPinkyCurled) {
            return SpeakerGesture.POINTING;
        }

        return SpeakerGesture.UNKNOWN;
    }

    /**
     * Returns TRUE if the finger is curled.
     * Logic: Calculates distance from Wrist to Tip vs Wrist to Knuckle (MCP).
     * If Tip is closer to Wrist than Knuckle is, it's curled.
     */
    private static boolean isCurled(NormalizedLandmark wrist, NormalizedLandmark tip, NormalizedLandmark mcp) {
        float distanceToTip = getDistance(wrist, tip);
        float distanceToMcp = getDistance(wrist, mcp);

        // If Tip is closer to wrist than the base knuckle, it's definitely curled.
        return distanceToTip < distanceToMcp;
    }

    // Simple Pythagorean distance formula (A^2 + B^2 = C^2)
    private static float getDistance(NormalizedLandmark p1, NormalizedLandmark p2) {
        return (float) Math.sqrt(
                Math.pow(p1.x() - p2.x(), 2) +
                        Math.pow(p1.y() - p2.y(), 2)
        );
    }
}