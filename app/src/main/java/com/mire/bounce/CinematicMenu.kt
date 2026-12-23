package com.mire.bounce

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A bounded, art-preserving forest animation. GPU-friendly bitmap mesh:
 * canopy and branch tips bend slightly, lower trunks/rocks stay anchored.
 * Nothing is allocated during drawing; low mode uses only a slow camera pan. */
internal class CinematicMenu {
    private companion object { const val COLS=18;const val ROWS=12;const val N=(COLS+1)*(ROWS+1) }
    private val bitmapPaint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val dest=RectF()
    private val verts=FloatArray(N*2)
    private val u=FloatArray(N)
    private val v=FloatArray(N)
    private val weights=FloatArray(N)
    private val glow=BallSkin.ALL.map { skin ->
        val rgb=skin.accent and 0x00ffffff
        RadialGradient(0f,0f,1f,intArrayOf(rgb or 0x79000000,rgb or 0x48000000,rgb or 0x15000000,rgb),
            floatArrayOf(0f,.45f,.72f,1f),Shader.TileMode.CLAMP)
    }
    init {
        for(row in 0..ROWS)for(col in 0..COLS) {
            val i=row*(COLS+1)+col
            val x=col.toFloat()/COLS;val y=row.toFloat()/ROWS
            u[i]=x;v[i]=y
            // Upper canopy and high branch tips move; the lower scene is still.
            val canopy=if(y<.64f)sin(y/.64f*Math.PI.toFloat())*(1f-y/.64f*.44f) else 0f
            val edge=.58f+abs(x-.5f)*.84f
            weights[i]=canopy*edge
        }
    }

    fun forest(c: Canvas,bitmap: Bitmap?,box: MenuBox,time: Float,low: Boolean) {
        if(bitmap==null)return
        val t=time
        val zoom=1.085f+.012f*sin(t*.23f)
        val scale=max(box.width/bitmap.width,box.height/bitmap.height)*zoom
        val bw=bitmap.width*scale;val bh=bitmap.height*scale
        val l=box.cx-bw*.5f+box.width*.012f*sin(t*.24f)
        val top=box.cy-bh*.5f+box.height*.008f*cos(t*.19f)
        c.save()
        c.clipRect(box.left,box.top,box.right,box.bottom)
        if(low) {
            dest.set(l,top,l+bw,top+bh)
            c.drawBitmap(bitmap,null,dest,bitmapPaint)
        } else {
            val amp=min(box.width,box.height)*.020f
            for(i in 0 until N) {
                val bend=weights[i]*amp
                verts[i*2]=l+u[i]*bw+bend*sin(t*1.07f+u[i]*5.5f+v[i]*2f)
                verts[i*2+1]=top+v[i]*bh+bend*.25f*sin(t*.78f+u[i]*3f-v[i]*4f)
            }
            c.drawBitmapMesh(bitmap,COLS,ROWS,verts,0,null,0,bitmapPaint)
        }
        c.restore()
    }

    /** Sparse drifting forest motes. No bitmap, blur or particle allocations. */
    fun motes(c: Canvas,box: MenuBox,time: Float,low: Boolean) {
        val count=if(low) 5 else 15
        for(i in 0 until count) {
            val phase=i*2.399963f
            val drift=(time*.012f+i*.173f)%1f
            val x=box.left+box.width*(.12f+.76f*((i*.618034f)%1f))+
                box.width*.017f*sin(time*.38f+phase)
            val y=box.bottom-box.height*(.10f+.76f*drift)
            val envelope=sin(drift*Math.PI.toFloat()).coerceIn(0f,1f)
            val alpha=(82f*envelope*(.65f+.35f*sin(time*.8f+phase))).toInt().coerceIn(0,95)
            val r=min(box.width,box.height)*(.0015f+i%3*.00055f)
            paint.shader=null;paint.style=Paint.Style.FILL
            paint.color=Color.argb(alpha,172,239,213)
            c.drawCircle(x,y,r,paint)
        }
    }

    /** Pulsing halo, broken wisps and slowly orbiting sparks, tinted to the
     * currently equipped world skin. The real sprite is painted above this. */
    fun aura(c: Canvas,x: Float,y: Float,r: Float,time: Float,skin: BallSkin,low: Boolean) {
        val pulse=1f+.065f*sin(time*1.8f)
        c.save();c.translate(x,y)
        c.save();c.scale(r*1.76f*pulse,r*1.76f*pulse)
        paint.color=Color.WHITE;paint.style=Paint.Style.FILL
        paint.shader=glow[skin.ordinal]
        c.drawCircle(0f,0f,1f,paint)
        paint.shader=null;c.restore()
        c.scale(r,r)
        if(!low) {
            paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND
            paint.color=(skin.trail and 0x00ffffff) or 0x58000000
            paint.strokeWidth=.060f
            c.save();c.rotate(time*13f%360f)
            c.drawArc(-1.18f,-1.11f,1.18f,1.11f,12f,104f,false,paint)
            c.drawArc(-1.25f,-1.19f,1.25f,1.19f,205f,82f,false,paint)
            paint.color=(skin.trailLight and 0x00ffffff) or 0xc2000000.toInt()
            paint.strokeWidth=.014f
            c.drawArc(-1.18f,-1.11f,1.18f,1.11f,28f,65f,false,paint)
            c.drawArc(-1.25f,-1.19f,1.25f,1.19f,219f,50f,false,paint)
            c.restore()
        }
        paint.style=Paint.Style.FILL
        val sparks=if(low) 4 else 10
        for(i in 0 until sparks) {
            val a=time*(.36f+i%3*.055f)+i*2.399963f
            val rr=1.05f+i%4*.085f+.045f*sin(time*1.5f+i)
            val alpha=(115f+65f*sin(time*1.3f+i*2f)).toInt().coerceIn(0,255)
            paint.color=(skin.trailLight and 0x00ffffff) or (alpha shl 24)
            c.drawCircle(rr*cos(a),rr*sin(a),.014f+i%3*.008f,paint)
        }
        c.restore()
    }
}
