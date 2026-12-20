package com.mire.bounce

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/** Enchanted-metal HUD: shared serif baseline, fine gold flourishes and a
 * continuous ring gauge. Drawing does not affect collision or input. */
internal class HudArt(private val spiritArt: SpiritArt) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val track = Path()
    private val rect = RectF()
    private val serif = Typeface.create("serif",Typeface.BOLD)
    private val gold = 0xffdcba75.toInt()
    private val pale = 0xffffe6af.toInt()
    private val pearl = 0xfffff5dd.toInt()
    private val emerald = 0xffa9f6ba.toInt()
    private val muted = 0xffb7c5b6.toInt()
    private val shadow = 0xe00b1a20.toInt()
    private val normalControl = RadialGradient(0f,0f,1f,
        intArrayOf(0xc42c4350.toInt(),0xc110242c.toInt(),0xe509141b.toInt()),
        floatArrayOf(0f,.65f,1f),Shader.TileMode.CLAMP)
    private val pressedControl = RadialGradient(0f,0f,1f,
        intArrayOf(0xe785dbea.toInt(),0xdc287c89.toInt(),0xec10262c.toInt()),
        floatArrayOf(0f,.53f,1f),Shader.TileMode.CLAMP)

    private fun fill(color: Int) {
        paint.shader=null
        paint.style=Paint.Style.FILL
        paint.color=color
    }
    private fun stroke(color: Int, width: Float) {
        fill(color)
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=max(1f,width)
        paint.strokeCap=Paint.Cap.ROUND
        paint.strokeJoin=Paint.Join.ROUND
    }
    private fun jewel(c: Canvas,x: Float,y: Float,r: Float,color: Int) {
        fill(color)
        path.rewind()
        path.moveTo(x,y-r);path.lineTo(x+r*.72f,y);path.lineTo(x,y+r);path.lineTo(x-r*.72f,y)
        path.close()
        c.drawPath(path,paint)
    }

    /** Arched relic silhouette. Both sides and every ornament stay inside b. */
    private fun outline(b: MenuBox, inset: Float) {
        val l=b.left+inset;val r=b.right-inset
        val t=b.top+inset;val z=b.bottom-inset
        val h=z-t;val cy=(t+z)*.5f
        val d=min(h*.32f,(r-l)*.24f)
        path.rewind()
        path.moveTo(l+d,t)
        path.lineTo(r-d,t)
        path.cubicTo(r-d*.30f,t,r-d*.58f,cy-d*.35f,r,cy)
        path.cubicTo(r-d*.58f,cy+d*.35f,r-d*.30f,z,r-d,z)
        path.lineTo(l+d,z)
        path.cubicTo(l+d*.30f,z,l+d*.58f,cy+d*.35f,l,cy)
        path.cubicTo(l+d*.58f,cy-d*.35f,l+d*.30f,t,l+d,t)
        path.close()
    }
    fun plaque(c: Canvas,b: MenuBox,accent: Int=gold) {
        val h=b.height
        val sw=max(1f,h*.025f)
        outline(b,sw*.7f)
        fill(shadow);c.drawPath(path,paint)
        stroke(0xff99764d.toInt(),sw*1.5f);c.drawPath(path,paint)
        outline(b,h*.065f+sw*.6f)
        stroke((accent and 0x00ffffff) or 0x9a000000.toInt(),sw*.62f)
        c.drawPath(path,paint)
        val q=h*.060f
        jewel(c,b.left+h*.11f,b.cy,q,accent)
        jewel(c,b.right-h*.11f,b.cy,q,accent)
    }
    private fun text(c: Canvas,value: String,x: Float,y: Float,size: Float,width: Float,color: Int,
                     align: Paint.Align=Paint.Align.CENTER) {
        fill(color)
        paint.typeface=serif
        paint.textSize=max(1f,size)
        val tw=paint.measureText(value)
        if(tw>width&&tw>0f) paint.textSize*=width.coerceAtLeast(1f)/tw
        paint.textAlign=align
        c.drawText(value,x,y-(paint.ascent()+paint.descent())*.5f,paint)
    }
    private fun centerLine(b: MenuBox)=b.top+b.height*.45f

    fun drawLife(c: Canvas,b: MenuBox,label: String,skin: BallSkin) {
        plaque(c,b)
        val h=b.height
        val y=centerLine(b)
        val radius=h*.23f
        val x=b.cx-h*.29f
        stroke(skin.accent,h*.025f)
        c.drawCircle(x,y,radius+h*.042f,paint)
        spiritArt.draw(c,x,y,radius,skin=skin)
        text(c,label,b.cx+h*.28f,y,h*.43f,b.width*.43f,pearl)
    }
    fun drawLevel(c: Canvas,b: MenuBox,label: String) {
        plaque(c,b)
        text(c,label,b.cx,centerLine(b),b.height*.37f,b.width-b.height*.50f,pearl)
        // A fine centered underline matches the visual weight of the ring gauge.
        val q=b.height*.045f
        jewel(c,b.cx,b.top+b.height*.78f,q,gold)
    }
    fun drawFps(c: Canvas,b: MenuBox,label: String) {
        plaque(c,b,muted)
        text(c,label,b.cx,b.cy,b.height*.55f,b.width-b.height*.55f,muted)
    }

    fun drawRings(c: Canvas,b: MenuBox,count: String,rings: Int,total: Int) {
        plaque(c,b)
        val h=b.height
        val accent=if(rings>=total&&total>0) emerald else pale
        val iconR=h*.17f
        val iconGap=h*.11f
        val y=centerLine(b)
        // Center the actual icon-plus-count group on every frame.
        // Reserve interior space so even the longest label never touches ornaments.
        fill(accent)
        paint.typeface=serif
        paint.textSize=h*.40f
        val countW=paint.measureText(count).coerceAtMost(b.width-h*.91f)
        val groupW=iconR*2f+iconGap+countW
        val left=b.cx-groupW*.5f
        val rx=left+iconR
        stroke(0xff8c682f.toInt(),h*.090f);c.drawCircle(rx,y,iconR,paint)
        stroke(accent,h*.046f);c.drawCircle(rx,y,iconR,paint)
        stroke(pearl,h*.020f);c.drawArc(rx-iconR,y-iconR,rx+iconR,y+iconR,195f,90f,false,paint)
        text(c,count,left+iconR*2f+iconGap,y,h*.40f,countW,accent,Paint.Align.LEFT)

        // One shape, one start and end. Clip the amount to the exact track
        // instead of cutting a second slanted shape which leaves a visible gap.
        val l=b.left+h*.29f
        val r=b.right-h*.29f
        val t=b.top+h*.74f
        val z=b.top+h*.84f
        rect.set(l,t,r,z)
        val radius=(z-t)*.5f
        track.rewind();track.addRoundRect(rect,radius,radius,Path.Direction.CW)
        fill(0xff44382a.toInt());c.drawPath(track,paint)
        val fraction=(rings.toFloat()/total.coerceAtLeast(1)).coerceIn(0f,1f)
        if(fraction>0f) {
            c.save();c.clipPath(track)
            fill(accent)
            c.drawRect(l,t,l+(r-l)*fraction,z,paint)
            c.restore()
        }
        stroke(0xffbc9656.toInt(),max(1f,h*.012f));c.drawPath(track,paint)
    }
    fun drawPause(c: Canvas,b: MenuBox) {
        plaque(c,b)
        val h=b.height
        val y=centerLine(b)
        val bw=h*.080f
        val dist=h*.078f
        val half=h*.17f
        fill(pearl)
        c.drawRoundRect(b.cx-dist-bw,y-half,b.cx-dist,y+half,bw*.35f,bw*.35f,paint)
        c.drawRoundRect(b.cx+dist,y-half,b.cx+dist+bw,y+half,bw*.35f,bw*.35f,paint)
    }
    fun drawIntro(c: Canvas,b: MenuBox,name: String,opacity: Float) {
        val a=(opacity.coerceIn(0f,1f)*255f).toInt()
        if(a<=0)return
        // Keep the same fading title treatment, but use the relic silhouette.
        outline(b,max(1f,b.height*.02f))
        fill(Color.argb(a*185/255,11,26,32));c.drawPath(path,paint)
        stroke(Color.argb(a*210/255,220,186,117),b.height*.021f);c.drawPath(path,paint)
        text(c,name,b.cx,b.cy,b.height*.55f,b.width-b.height*.55f,Color.argb(a,255,245,221))
    }
    /** Compact visible medallion; b remains the full original touch target. */
    fun drawControl(c: Canvas,b: RectF,pressed: Boolean,kind: Int,low: Boolean) {
        val r=min(b.width(),b.height())*.405f
        val x=b.centerX();val y=b.centerY()
        if(r<=0f)return
        c.save();c.translate(x,y);c.scale(r,r)
        fill(if(pressed) 0xe32b6a72.toInt() else 0xc111242c.toInt())
        if(!low) {
            paint.color=Color.WHITE
            paint.shader=if(pressed) pressedControl else normalControl
        }
        c.drawCircle(0f,0f,.98f,paint)
        paint.shader=null
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.037f
        paint.color=if(pressed) pearl else gold
        c.drawCircle(0f,0f,.96f,paint)
        paint.strokeWidth=.013f
        paint.color=if(pressed) pale else 0xaae0bd7c.toInt()
        c.drawCircle(0f,0f,.84f,paint)
        // Minimal four metal inlays, with no outer halo beyond the footprint.
        fill(if(pressed) pearl else gold)
        for(i in 0..3) {
            c.save();c.rotate(i*90f)
            path.rewind();path.moveTo(0f,-.98f);path.lineTo(.055f,-.88f)
            path.lineTo(0f,-.78f);path.lineTo(-.055f,-.88f);path.close()
            c.drawPath(path,paint);c.restore()
        }
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=.08f
        paint.strokeJoin=Paint.Join.ROUND
        paint.strokeCap=Paint.Cap.ROUND
        paint.color=pearl
        path.rewind()
        when(kind) {
            0 -> {path.moveTo(.20f,-.36f);path.lineTo(-.25f,0f);path.lineTo(.20f,.36f)}
            1 -> {path.moveTo(-.20f,-.36f);path.lineTo(.25f,0f);path.lineTo(-.20f,.36f)}
            else -> {path.moveTo(-.36f,.02f);path.lineTo(0f,-.36f);path.lineTo(.36f,.02f)
                path.moveTo(-.26f,.20f);path.lineTo(0f,-.07f);path.lineTo(.26f,.20f)}
        }
        c.drawPath(path,paint)
        c.restore()
        // Keep the JUMP caption out of the directional arrow's space.
        if(kind==2)text(c,"JUMP",x,y+r*.51f,r*.23f,r*1.15f,pearl)
    }
}
