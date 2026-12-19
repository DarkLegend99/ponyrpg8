package com.ponyrpg.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ponyrpg.PonyRpgMod;
import com.ponyrpg.data.*;
import com.ponyrpg.server.SpellCaster;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Mod.EventBusSubscriber(modid=PonyRpgMod.MODID,value=Dist.CLIENT)
public final class ClientBeam {
    private ClientBeam() {}
    private static final BeamModel MODEL=new BeamModel();
    @SubscribeEvent public static void onRenderLevel(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null) return;
        float pt=e.getPartialTick();
        Vec3 cam=e.getCamera().getPosition();
        MultiBufferSource.BufferSource buf=mc.renderBuffers().bufferSource();
        VertexConsumer vc=null;
        for(Player p:mc.level.players()){
            PlayerRpgData d=RpgCapabilityHelper.get(p);
            if(d==null||!d.created||!d.beamOn||d.race!=Race.UNICORN||p.isInvisible()||p.isSpectator()) continue;
            if(vc==null) vc=buf.getBuffer(RenderType.lightning());
            renderBeam(p,d,pt,cam,e.getPoseStack(),vc);
        }
        if(vc!=null) buf.endBatch(RenderType.lightning());
    }
    private static void renderBeam(Player p,PlayerRpgData d,float pt,Vec3 cam,PoseStack ps,VertexConsumer vc){
        boolean flying=p==Minecraft.getInstance().player?ClientFlight.active:d.flying;
        boolean wings=flying&&d.race.canFly();
        PonyModel model=PonyModel.of(d.race);
        model.setupAnim(PonyRenderer.pose(p,d,pt,flying,wings));
        PoseStack horn=new PoseStack();
        PonyRenderer.applyRoot(p,d,pt,horn,flying);
        model.applyHornTip(horn);
        Vector3f off=horn.last().pose().transformPosition(new Vector3f());
        Vec3 from=new Vec3(Mth.lerp(pt,p.xo,p.getX()),Mth.lerp(pt,p.yo,p.getY()),Mth.lerp(pt,p.zo,p.getZ())).add(off.x(),off.y(),off.z());
        double range=Balance.beamRange(d.level(Stat.MAGIC));
        Vec3 eye=p.getEyePosition(pt),look=p.getViewVector(pt).normalize();
        SpellCaster.Hit h=SpellCaster.trace(p,eye,look,range);
        Vec3 delta=h.pos().subtract(from);
        float len=(float)delta.length();
        if(len<.1f)return;
        Vec3 dir=delta.normalize();
        boolean hit=h.entity()!=null||h.pos().distanceTo(eye.add(look.scale(range)))>.01;
        ps.pushPose();
        ps.translate(from.x-cam.x,from.y-cam.y,from.z-cam.z);
        ps.mulPose(new Quaternionf().rotationTo(0f,0f,1f,(float)dir.x,(float)dir.y,(float)dir.z));
        MODEL.render(ps,vc,len,(p.tickCount+pt)/20f,p.getId()*.7f,d.magicColor(),hit);
        ps.popPose();
    }
}
