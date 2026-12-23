// Rótulos sobre la planta 3D para abrir cada lugar con inventario (oficina, bodega, cuarto frío…).
// Muestran cuánto necesita atención, y al caminar solo se ven de cerca y de frente.

import { CSS2DObject } from 'three/addons/renderers/CSS2DRenderer.js';
import { Vector3 } from 'three';
import { PLACES, placeAnchor } from '../prod/places.js';
import { itemsInPlace, summarize } from '../prod/inventory.js';
import { coldStock } from '../prod/stockLinks.js';
import { fmt } from '../core/state.js';

export class PlaceChips {
  constructor(viewer, onOpen) {
    this.viewer = viewer;
    this.onOpen = onOpen;
    this.chips = new Map();
    this._fwd = new Vector3();
    viewer.onUpdate(() => this._walkVisibility());
  }

  sync(inventory, objects, visible = true) {
    this.visible = visible;
    for (const p of PLACES) {
      const o = placeAnchor(p.id, objects);
      let c = this.chips.get(p.id);
      if (!o) {
        if (c) {
          c.removeFromParent();
          c.element.remove();
          this.chips.delete(p.id);
        }
        continue;
      }
      if (!c) {
        const el = document.createElement('button');
        el.className = 'place-chip';
        el.onclick = (e) => {
          e.stopPropagation();
          this.onOpen(p.id);
        };
        c = new CSS2DObject(el);
        this.viewer.extraGroup.add(c);
        this.chips.set(p.id, c);
      }
      const s = summarize(itemsInPlace(inventory, p.id));
      const cold = p.id === 'cuarto_frio' ? coldStock(inventory).crates : 0;
      const html = `<span>${p.icon}</span><b>${p.name}</b>${cold ? `<small>${fmt(cold, 0)} canastas</small>` : ''}${s.alerts ? `<em class="${s.no || s.vence ? 'bad' : ''}">${s.alerts}</em>` : ''}`;
      if (c.element.innerHTML !== html) c.element.innerHTML = html;
      c.element.title = `Abrir ${p.name.toLowerCase()}`;
      c.position.set(o.x, Math.min(1.9, (o.h || 1) + 0.55), o.z);
      c.visible = visible;
    }
  }

  _walkVisibility() {
    if (!this.visible) return;
    const walk = this.viewer.walkMode;
    if (!walk && !this._was) return;
    this._was = walk;
    const cam = this.viewer.camera.position;
    this.viewer.camera.getWorldDirection(this._fwd);
    for (const c of this.chips.values()) {
      const dx = c.position.x - cam.x;
      const dz = c.position.z - cam.z;
      const d = Math.hypot(dx, dz);
      c.visible = !walk || (d < 5.5 && (dx * this._fwd.x + dz * this._fwd.z) / Math.max(d, 0.01) > 0.45);
    }
  }
}
