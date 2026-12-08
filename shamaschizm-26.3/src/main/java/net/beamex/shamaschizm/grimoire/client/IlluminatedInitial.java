package net.beamex.shamaschizm.grimoire.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Transparent calligraphy and vine artwork; the screen applies the physical leaf's tear mask. */
final class IlluminatedInitial {
    private static final Identifier ATLAS=Identifier.fromNamespaceAndPath("shamaschizm",
            "textures/gui/grimoire/illuminated_initials.png");
    private IlluminatedInitial(){}
    static void draw(GuiGraphicsExtractor g,Font font,String letter,int x,int y){
        int cell=switch(letter){case "I"->0;case "V"->1;case "F"->2;case "H"->3;default->-1;};
        if(cell>=0){
            float u=(cell%2)*.5F,v=(cell/2)*.5F;
            g.blit(ATLAS,x,y,x+30,y+39,u,u+.5F,v,v+.5F);
            return;
        }
        // Future chapter initials remain readable until their artwork is added.
        float scale=Math.min(3F,26F/Math.max(1,font.width(letter)));
        g.pose().pushMatrix();g.pose().translate(x+(30-font.width(letter)*scale)/2F,y+5);
        g.pose().scale(scale,scale);g.text(font,letter,0,0,0xFF264C65,false);g.pose().popMatrix();
    }
}
