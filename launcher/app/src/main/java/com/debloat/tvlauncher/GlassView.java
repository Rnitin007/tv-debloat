package com.debloat.tvlauncher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** One translucent rounded rectangle that springs between focus targets. */
public class GlassView extends View {
    private float l, t, w, h, radius;
    private boolean placed;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final SpringAnimation sl, st, sw, sh, sr;

    private static FloatPropertyCompat<GlassView> prop(final int which) {
        return new FloatPropertyCompat<GlassView>("glass" + which) {
            @Override public float getValue(GlassView v) {
                switch (which) {
                    case 0: return v.l;
                    case 1: return v.t;
                    case 2: return v.w;
                    case 3: return v.h;
                    default: return v.radius;
                }
            }
            @Override public void setValue(GlassView v, float value) {
                switch (which) {
                    case 0: v.l = value; break;
                    case 1: v.t = value; break;
                    case 2: v.w = value; break;
                    case 3: v.h = value; break;
                    default: v.radius = value;
                }
                v.invalidate();
            }
        };
    }

    private SpringAnimation spring(int which) {
        SpringAnimation a = new SpringAnimation(this, prop(which));
        a.setSpring(new SpringForce().setStiffness(420f).setDampingRatio(0.74f));
        a.setMinimumVisibleChange(0.5f);
        return a;
    }

    public GlassView(Context c, float strokePx) {
        super(c);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x33FFFFFF);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(strokePx);
        stroke.setColor(0x88FFFFFF);
        sl = spring(0); st = spring(1); sw = spring(2); sh = spring(3); sr = spring(4);
        setWillNotDraw(false);
        setFocusable(false);
    }

    public void moveTo(float nl, float nt, float nw, float nh, float nr, boolean animate) {
        if (!placed || !animate) {
            placed = true;
            sl.cancel(); st.cancel(); sw.cancel(); sh.cancel(); sr.cancel();
            l = nl; t = nt; w = nw; h = nh; radius = nr;
            invalidate();
            return;
        }
        sl.animateToFinalPosition(nl);
        st.animateToFinalPosition(nt);
        sw.animateToFinalPosition(nw);
        sh.animateToFinalPosition(nh);
        sr.animateToFinalPosition(nr);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!placed) return;
        rect.set(l, t, l + w, t + h);
        canvas.drawRoundRect(rect, radius, radius, fill);
        canvas.drawRoundRect(rect, radius, radius, stroke);
    }
}
