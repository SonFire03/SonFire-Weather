package fr.sonfire.weather

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import kotlin.math.*

/** Procedural sky. No downloaded visuals or prerecorded weather animation. */
@Composable internal fun AnimatedSky(kind: Sky,day: Boolean,animated: Boolean,modifier: Modifier=Modifier,solar: SolarPhase=if(day)SolarPhase.DAY else SolarPhase.NIGHT) {
    val phase=if(animated) {
        val transition=rememberInfiniteTransition(label="sky")
        transition.animateFloat(0f,1f,infiniteRepeatable(tween(12000,easing=LinearEasing)),label="sky phase").value
    }else .3f
    Canvas(modifier) {
        val w=size.width;val h=size.height
        val storm=kind==Sky.STORM
        val colors=when {
            storm->listOf(Color(0xFF25223C),Color(0xFF292F4D),Color(0xFF0A1021))
            solar==SolarPhase.DAWN->listOf(Color(0xFF26234D),Color(0xFFB56D83),Color(0xFFF1BD91))
            solar==SolarPhase.DUSK->listOf(Color(0xFF252449),Color(0xFF995C84),Color(0xFFECA47D))
            !day->listOf(Color(0xFF0B0F2A),Color(0xFF282251),Color(0xFF101E33))
            kind==Sky.RAIN || kind==Sky.FOG->listOf(Color(0xFF263649),Color(0xFF53657A),Color(0xFF142B3D))
            else->listOf(Color(0xFF263C7E),Color(0xFF568EAA),Color(0xFF9BC5C0))
        }
        drawRect(Brush.verticalGradient(colors))
        if(!day && !storm && kind in listOf(Sky.CLEAR,Sky.CLOUD))repeat(55){i->
            val x=((i*137.53f)%997)/997*w;val y=((i*83.71f)%503)/503*h*.72f
            val a=.3f+.5f*(.5f+.5f*sin(i+phase*PI.toFloat()*2))
            drawCircle(Color.White.copy(alpha=a),if(i%4==0)2.2f else 1.1f,Offset(x,y))
        }
        val orb=Offset(w*.76f,if(solar in listOf(SolarPhase.DAWN,SolarPhase.DUSK))h*.49f else h*.23f);val r=w*.095f
        if(kind in listOf(Sky.CLEAR,Sky.CLOUD,Sky.UNKNOWN)) {
            drawCircle(Brush.radialGradient(listOf((if(day)Color(0xFFFFDA95)else Color(0xFFB9BAFF)).copy(alpha=.2f),Color.Transparent),orb,r*3.8f),r*3.8f,orb)
            drawCircle(if(day)Color(0xFFFFDE9D)else Color(0xFFE9E5FF),r,orb)
            if(!day)drawCircle(colors[0],r*.91f,orb+Offset(r*.5f,-r*.22f))
            if(day)repeat(12){i->val angle=(i/12f*2*PI+phase*.18).toFloat();drawLine(Color(0xFFFFDA95).copy(alpha=.4f),orb+Offset(cos(angle)*r*1.3f,sin(angle)*r*1.3f),orb+Offset(cos(angle)*r*1.6f,sin(angle)*r*1.6f),2.5f,StrokeCap.Round)}
        }
        if(kind!=Sky.CLEAR && kind!=Sky.UNKNOWN)repeat(if(kind==Sky.CLOUD)4 else 8){i->
            val cx=(i*.29f-.2f+sin(phase*2*PI.toFloat())*.055f)*w
            val cy=h*(.13f+(i%4)*.10f)
            val scale=w*(.13f+(i%3)*.025f)
            val color=if(storm)Color(0xFF424259)else if(day)Color(0xFFD7E5EE)else Color(0xFF686A8E)
            drawOval(color.copy(alpha=.10f+(i%3)*.035f),Offset(cx-scale*1.8f,cy),Size(scale*4,scale*.9f))
            drawCircle(color.copy(alpha=.10f),scale*.7f,Offset(cx,cy+scale*.1f))
            drawCircle(color.copy(alpha=.09f),scale*.5f,Offset(cx+scale*.8f,cy+scale*.15f))
        }
        if(kind==Sky.RAIN || kind==Sky.STORM)repeat(80){i->
            val x=((i*91.7f)%997)/997*w
            val y=((i*.173f+phase*8)%1f)*h
            drawLine(Color(0xFFB7D9F7).copy(alpha=.14f+(i%3)*.06f),Offset(x,y),Offset(x-w*.015f,y+h*.045f),1.8f,StrokeCap.Round)
        }
        if(kind==Sky.SNOW)repeat(65){i->
            val x=(((i*.371f+sin(phase*2*PI.toFloat()+i)*.025f)%1f)+1f)%1f*w
            val y=((i*.191f+phase*1.5f)%1f)*h
            drawCircle(Color.White.copy(alpha=.3f+(i%4)*.12f),2f+i%4,Offset(x,y))
        }
        if(kind==Sky.FOG)repeat(6){i->val y=h*(.15f+i*.12f);drawRect(Brush.verticalGradient(listOf(Color.Transparent,Color.White.copy(alpha=.07f),Color.Transparent),startY=y,endY=y+h*.15f),Offset(0f,y),Size(w,h*.15f))}
        // One brief bolt per 12 seconds, never a full-screen flash.
        if(storm && (!animated || phase in .42f.. .45f)) {
            val p=Path().apply {moveTo(w*.72f,h*.16f);lineTo(w*.65f,h*.29f);lineTo(w*.72f,h*.27f);lineTo(w*.66f,h*.40f);lineTo(w*.81f,h*.23f);lineTo(w*.73f,h*.25f);close()}
            drawPath(p,Color(0xFFDCD7FF).copy(alpha=.75f))
        }
        // Low-contrast landscape gives the sky depth without obscuring forecast text.
        repeat(2){layer->
            val p=Path().apply {moveTo(0f,h);lineTo(0f,h*(.77f+layer*.08f));cubicTo(w*.2f,h*(.62f+layer*.1f),w*.32f,h*.96f,w*.57f,h*(.74f+layer*.1f));cubicTo(w*.8f,h*(.60f+layer*.12f),w*.9f,h*.85f,w,h*(.73f+layer*.09f));lineTo(w,h);close()}
            drawPath(p,Color(0xFF101D35).copy(alpha=.18f+layer*.15f))
        }
        drawRect(Brush.verticalGradient(listOf(Color(0xFF080E1C).copy(alpha=.08f),Color(0xFF080E1C).copy(alpha=.35f),Color(0xFF080E1C))))
    }
}
