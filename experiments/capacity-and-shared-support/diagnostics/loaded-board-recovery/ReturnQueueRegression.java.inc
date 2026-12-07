            // Replay the actual observed order-2 queue pose as an isolated
            // model input, with native X/Z and model deck height. No fixture
            // position is substituted for the actual native acceptance run.
            var offered2=original.stream().filter(t->t.order()==2).findFirst().orElseThrow();
            var body2=(Villager)s.level.getEntity(bindings.get(offered2.person()).entity());
            var savedBox=body2.getBoundingBox();boolean savedGround=body2.onGround();
            var targetMethod=NativeLiftAccess.class.getDeclaredMethod("target",Person.class,Ticket.class);targetMethod.setAccessible(true);
            var queueTile=lower.queue().stream().filter(k->k.x()==1044&&k.z()==1041).findFirst().orElseThrow();
            body2.setPos(1044.3740626074873,queueTile.y(),1041.465769703547);body2.ground=true;body2.setNoAi(true);
            try{
                var target=(Optional<?>)targetMethod.invoke(lift,rt.root.people.require(offered2.person()),offered2);
                need(target.isPresent(),"observed safe queue pose has no return target");
                var feetMethod=target.get().getClass().getDeclaredMethod("feet");feetMethod.setAccessible(true);
                need(queueTile.equals(feetMethod.invoke(target.get())),"native queue regression: unnecessary origin return target "+target);
                var returnBefore=body2.getBoundingBox();presence.movementTick(new EntityTickEvent.Pre(body2));
                need(sameBox(returnBefore,body2.getBoundingBox())&&body2.isNoAi(),"safe queue occupant was started moving");
                var intruder=new Villager(EntityTypes.VILLAGER,s.level);intruder.setPos(queueTile.x()+.5,queueTile.y(),queueTile.z()+.5);s.level.bodies.add(intruder);
                try{
                    var blocked=(Optional<?>)targetMethod.invoke(lift,rt.root.people.require(offered2.person()),offered2);
                    need(blocked.isEmpty()||!queueTile.equals(feetMethod.invoke(blocked.get())),"foreign body allowed local return");
                    need(lift.prove(LiftFleet.Check.RETURN_TO_QUEUE,rt.root.lifts.action(CAR).orElseThrow(),service,car(rt),List.of(offered2),manifest(rt))==Proof.DENIED,"foreign body allowed safe return receipt");
                }finally{s.level.bodies.remove(intruder);}
                System.out.println("NATIVE_QUEUE_POSE_MODEL_PASS order=2 safe original tile retained, hard blocker denied");
            }finally{body2.setPos((savedBox.minX+savedBox.maxX)/2,savedBox.minY,(savedBox.minZ+savedBox.maxZ)/2);body2.ground=savedGround;body2.setNoAi(true);}
