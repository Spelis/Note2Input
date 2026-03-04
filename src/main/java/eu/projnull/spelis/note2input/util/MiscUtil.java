package eu.projnull.spelis.note2input.util;

import net.minecraft.util.math.MathHelper;

public class MiscUtil {
    public static float normalizeDb(double db) {
        double minDb = -60, maxDb = -30;
        double clamped = MathHelper.clamp(db, minDb, maxDb);
        return (float) ((clamped - minDb) / (maxDb - minDb));
    }
}
