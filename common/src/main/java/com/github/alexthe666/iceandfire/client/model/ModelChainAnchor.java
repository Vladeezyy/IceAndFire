package com.github.alexthe666.iceandfire.client.model;

import com.github.alexthe666.iceandfire.entity.EntityChainTie;
import com.google.common.collect.ImmutableList;
import dev.vladeezyy.rampart.client.model.basic.BasicEntityModel;
import dev.vladeezyy.rampart.client.model.basic.BasicModelPart;
import org.jetbrains.annotations.NotNull;

/** The end of a chain on the ground: an iron weight with a ring. */
public class ModelChainAnchor extends BasicEntityModel<EntityChainTie> {
    private final Iterable<BasicModelPart> parts;

    public ModelChainAnchor() {
        BasicModelPart weight = new BasicModelPart(32, 16, 0, 0);
        weight.addBox(-3.0F, 12.0F, -3.0F, 6, 4, 6);
        BasicModelPart ring = new BasicModelPart(32, 16, 0, 10);
        ring.addBox(-2.0F, 8.5F, -0.5F, 4, 4, 1);
        this.parts = ImmutableList.of(weight, ring);
    }

    @Override
    public void setupAnim(@NotNull EntityChainTie entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public Iterable<BasicModelPart> parts() {
        return this.parts;
    }
}
