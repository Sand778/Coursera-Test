extends Node
## Adaptador de Epic Games Store para Estirpe. Requiere el complemento "epic-online-services-godot" (EOSG).
## Instalacion: copia este archivo a res://addons/estirpe_epic/epic_adapter.gd y rellena los ajustes
## estirpe/epic/* del proyecto. El juego lo detecta solo (src/platform/platform.gd).
## AVISO: escrito con la documentacion del complemento, sin poder ejecutarlo contra Epic. Pruebalo en el sandbox de desarrollo.
signal ready_ok
signal prices(d: Dictionary)
signal purchase(sku: String, ok: bool, msg: String)
## sku del juego -> identificadores de Epic. offer = ID de oferta; ent = nombre del entitlement consumible
var items := {}
var logged := false
var busy := false

func _ready() -> void:
	items = ProjectSettings.get_setting("estirpe/epic/items", {})
	var cr := HCredentials.new(); cr.product_name = "Estirpe"; cr.product_version = String(ProjectSettings.get_setting("application/config/version", "1.0"))
	for k in ["product_id", "sandbox_id", "deployment_id", "client_id", "client_secret"]: cr.set(k, String(ProjectSettings.get_setting("estirpe/epic/" + k, "")))
	if cr.product_id == "": push_warning("Epic: faltan los ajustes estirpe/epic/*"); return
	if not await HPlatform.setup_eos_async(cr): push_warning("Epic: no se pudo iniciar"); return
	var code := _launcher_code()
	if code == "": push_warning("Epic: abre el juego desde el lanzador"); return
	var o = EOS.Auth.LoginOptions.new(); o.credentials = EOS.Auth.Credentials.new(); o.credentials.type = EOS.Auth.LoginCredentialType.ExchangeCode; o.credentials.token = code; o.scope_flags = EOS.Auth.ScopeFlags.BasicProfile
	EOS.Auth.AuthInterface.login(o); var r: Dictionary = await IEOS.auth_interface_login_callback
	if not EOS.is_success(r): push_warning("Epic: " + EOS.result_str(r)); return
	EOSGRuntime.local_epic_account_id = r.local_user_id; logged = true; ready_ok.emit(); await _offers(); await recover()
## el lanzador pasa -AUTH_TYPE=exchangecode -AUTH_PASSWORD=<codigo>
func _launcher_code() -> String:
	for a in OS.get_cmdline_args(): if a.begins_with("-AUTH_PASSWORD="): return a.trim_prefix("-AUTH_PASSWORD=")
	return ""
func has_store() -> bool: return logged and not items.is_empty()
func _offers() -> void:
	EOS.Ecom.EcomInterface.query_offers(EOS.Ecom.QueryOffersOptions.new())
	if not EOS.is_success(await IEOS.ecom_interface_query_offers_callback): return
	var out := {}
	for i in EOS.Ecom.EcomInterface.get_offer_count(EOS.Ecom.GetOfferCountOptions.new()):
		var o = EOS.Ecom.CopyOfferByIndexOptions.new(); o.offer_index = i; var r = EOS.Ecom.EcomInterface.copy_offer_by_index(o)
		if not EOS.is_success(r): continue
		for s in items: if items[s].offer == r.offer.id: out[s] = "%s %s" % [String.num(float(r.offer.current_price64) / pow(10, int(r.offer.decimal_point)), int(r.offer.decimal_point)), r.offer.currency_code]
	prices.emit(out)
func buy(sku: String) -> void:
	if busy or not items.has(sku): purchase.emit(sku, false, ""); return
	busy = true; var o = EOS.Ecom.CheckoutOptions.new(); o.entries = [{offer_id=items[sku].offer}]; EOS.Ecom.EcomInterface.checkout(o); var r: Dictionary = await IEOS.ecom_interface_checkout_callback; busy = false
	if not EOS.is_success(r): purchase.emit(sku, false, T.s("Compra cancelada. No se te ha cobrado nada.|Purchase cancelled. You have not been charged.")); return
	if await recover() == 0: purchase.emit(sku, false, T.s("El pago se está comprobando. Vuelve a abrir la tienda en un momento.|The payment is being verified. Open the store again in a moment."))
## entrega lo comprado y sin canjear. Primero canjea y despues entrega: nunca se duplica
func recover() -> int:
	if not logged or G.sim == null: return 0
	EOS.Ecom.EcomInterface.query_entitlements(EOS.Ecom.QueryEntitlementsOptions.new())
	if not EOS.is_success(await IEOS.ecom_interface_query_entitlements_callback): return 0
	var n := 0
	for i in EOS.Ecom.EcomInterface.get_entitlements_count(EOS.Ecom.GetEntitlementsCountOptions.new()):
		var o = EOS.Ecom.CopyEntitlementByIndexOptions.new(); o.entitlement_index = i; var r = EOS.Ecom.EcomInterface.copy_entitlement_by_index(o)
		if not EOS.is_success(r) or r.entitlement.redeemed: continue
		for s in items:
			if items[s].ent != r.entitlement.entitlement_name: continue
			var q = EOS.Ecom.RedeemEntitlementsOptions.new(); q.entitlement_ids = [r.entitlement.entitlement_id]; EOS.Ecom.EcomInterface.redeem_entitlements(q)
			if EOS.is_success(await IEOS.ecom_interface_redeem_entitlements_callback): n += 1; purchase.emit(s, true, "")
	return n
func unlock(id: String) -> void:
	if not logged: return
	var o = EOS.Achievements.UnlockAchievementsOptions.new(); o.user_id = EOSGRuntime.local_product_user_id; o.achievement_ids = [id]; EOS.Achievements.AchievementsInterface.unlock_achievements(o); await IEOS.achievements_interface_unlock_achievements_callback
