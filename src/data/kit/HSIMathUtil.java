package data.kit;

import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.util.Misc;

public class HSIMathUtil {
    public static float getVectorAngle(Vector2f vector){
        float angle = Misc.getAngleInDegrees(vector);
        if(angle<0f) angle+=360f;
        return angle;
    }

    public static float getNormalizedAngle(float angle){
        float ang = angle;
        if(ang<0) ang+=360f;
        return ang%360f;
    }
}
