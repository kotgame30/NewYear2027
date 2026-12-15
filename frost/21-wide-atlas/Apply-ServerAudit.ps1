param([Parameter(Mandatory)][string]$Tree)
$ErrorActionPreference='Stop'
# Patch only the temporary source tree assembled for stage 21. Require each anchor once.
function Update-AuditSource([string]$File,[string]$Before,[string]$After){
    $path=Join-Path $Tree "groundwork/$File.java"
    $text=[IO.File]::ReadAllText($path).Replace("`r`n","`n")
    $from=$Before.Replace("`r`n","`n")
    if([regex]::Matches($text,[regex]::Escape($from)).Count -ne 1){throw "Audit source mismatch: $File / $from"}
    [IO.File]::WriteAllText($path,$text.Replace($from,$After.Replace("`r`n","`n")))
}

# A dedicated expanded world must have protection before the first guest enters.
Update-AuditSource Integrated 'if (Files.exists(root.resolve("lucky-integrated.nbt"))) fail(' 'if (ExpandedLuck.ENABLED || Files.exists(root.resolve("lucky-integrated.nbt"))) fail('
Update-AuditSource Integrated 'for (String row : Files.readAllLines(manifest).stream().skip(1).toList()) {' @'
if (!Groundwork.protects(server.overworld(),new BlockPos(1680,66,-1576)))
                throw new IOException("Shelter protection missing: check manifest header and border");
            for (String row : Files.readAllLines(manifest).stream().skip(1).toList()) {
'@
Update-AuditSource Integrated 'if (!server.overworld().getWorldBorder().isWithinBounds(pos) || sites.put' @'
if (fields.length!=8 || server.overworld().isOutsideBuildHeight(pos)
                    || ExpandedLuck.outsideCore(pos.getX(),pos.getZ())
                    || !server.overworld().getWorldBorder().isWithinBounds(pos) || sites.put
'@
Update-AuditSource Integrated 'return ready() && !arena.active() && p==player && survival(player)' @'
return ready() && !arena.active() && p==player && survival(player)
                && player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && !arena.pending(player)
                && trader.getTags().contains(VENDOR) && player.hasLineOfSight(trader)
'@

# Validate the stored owner and data before loading any recovery snapshot.
Update-AuditSource SurvivalStore 'if(state.getInt("format")!=1)throw new IOException("Unsupported survival journal");' @'
if(state.getInt("format")!=1)throw new IOException("Unsupported survival journal");
            validate(state);
'@
Update-AuditSource SurvivalStore 'CompoundTag view(){return state;}' @'
private static void validate(CompoundTag root) throws IOException {
        for(String key:java.util.List.of("used","event","grants","recovery","skillLuckyPoints","winterStats","pacts","wild"))
            if(root.contains(key) && !root.contains(key,Tag.TAG_COMPOUND))
                throw new IOException("Invalid journal field: "+key);
        var event=root.getCompound("event");
        if(root.contains("event") && (!java.util.Set.of("pause","active","return").contains(event.getString("phase"))
            || event.getString("id").isBlank() || (event.contains("players") && !event.contains("players",Tag.TAG_COMPOUND))))
            throw new IOException("Invalid transfer journal");
        var players=event.getCompound("players");
        for(String owner:players.getAllKeys()){
            var record=players.getCompound(owner);
            var snapshot=record.getCompound("snapshot");
            if(record.getString("id").isBlank() || record.getString("dimension").isBlank()
                || !snapshot.hasUUID("UUID") || !owner.equals(snapshot.getUUID("UUID").toString())
                || !snapshot.contains("Inventory",Tag.TAG_LIST))
                throw new IOException("Incomplete recovery snapshot");
            for(String key:java.util.List.of("x","y","z","pitch","yaw"))
                if(!record.contains(key,Tag.TAG_ANY_NUMERIC) || !Double.isFinite(record.getDouble(key)))
                    throw new IOException("Invalid return position");
        }
        var grants=root.getCompound("grants");
        for(String id:grants.getAllKeys()){
            var grant=grants.getCompound(id);
            if(id.isBlank() || grant.getInt("coins")<1 || grant.getInt("coins")>3 ||
                !java.util.UUID.fromString(grant.getString("player")).toString().equals(grant.getString("player")))
                throw new IOException("Invalid queued award");
        }
    }

    CompoundTag view(){return state;}
'@

# Keep idempotency receipts across death until the queue is durably retired.
Update-AuditSource Integrated 'var applied = SurvivalStore.child(p.getPersistentData(),"lucky_paid");' @'
var persistent=SurvivalStore.child(p.getPersistentData(),Player.PERSISTED_NBT_TAG);
            var applied = SurvivalStore.child(persistent,"lucky_paid");
            var legacy=p.getPersistentData().getCompound("lucky_paid");
            if(legacy.getBoolean(id)) applied.putBoolean(id,true);
'@
Update-AuditSource Integrated 'catch (IOException failure) { error("Grant remains queued",failure); }' @'
catch (IOException failure) { fail(failure); return; }
            applied.remove(id);
            legacy.remove(id);
'@
Update-AuditSource Integrated 'if (!arena.active() && !store.view().getCompound("grants").isEmpty() && server.getTickCount()%20==0)' 'if (ready() && !arena.active() && server.getTickCount()%20==0 && !store.view().getCompound("grants").isEmpty())'
Update-AuditSource Integrated 'if (survival(p) && p.isAlive() && !arena.pending(p)) deliver(p);' 'if (ready() && survival(p) && p.isAlive() && !p.hasDisconnected() && !arena.pending(p)) deliver(p);'
Update-AuditSource Recovery 'catch(IOException failure) { Integrated.error("Recovery remains queued",failure); }' 'catch(IOException failure) { mod.fail(failure); }'

# The mine has one winner and one chest for the world. The receipt is saved
# with the winning inventory first. A retry can only reconcile the mine flag.
Update-AuditSource Integrated 'static boolean operational()' @'
static boolean payMine(ServerPlayer player,List<ItemStack> rewards) {
        var mod=current;
        if(mod==null || !mod.ready() || mod.arena.active() || mod.arena.pending(player)
                || !survival(player) || !player.isAlive() || player.hasDisconnected()
                || player.level()!=mod.server.overworld()) return false;
        var receipt=SurvivalStore.child(player.getPersistentData(),Player.PERSISTED_NBT_TAG);
        if(receipt.getBoolean("frostMineClaimed"))return true;
        return mod.inventoryTransaction(player,()->{
            for(var stack:rewards)if(!insert(player,stack.copy()))return false;
            receipt.putBoolean("frostMineClaimed",true);
            return true;
        },()->receipt.remove("frostMineClaimed"));
    }
    static boolean operational()
'@
Update-AuditSource BeaverMine 'if(!d.round.claim(player.getUUID(),loot))return;' @'
if(!Integrated.payMine(player,rewards)){
   tell(player,"Награда не сохранена. Проверь место и попробуй снова.");return;
  }
  if(!d.round.claim(player.getUUID(),loot))return;
'@
Update-AuditSource BeaverMine 'for(var stack:rewards)player.getInventory().add(stack);' '// Inventory and receipt committed together by payMine.'

Update-AuditSource Integrated 'static boolean operational()' @'
static boolean questAvailable(ServerPlayer p) {
        return operational() && !current.arena.active() && !current.arena.pending(p);
    }
    static boolean operational()
'@
