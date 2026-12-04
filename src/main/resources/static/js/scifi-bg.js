/**
 * 科幻融合动态背景（Sci-Fi Nexus）：
 * AI 神经粒子脉冲网 + 旋转全息轨道刻度环 HUD + 上升青色数据光流
 * 100% 本地离线 Canvas 渲染，自动适配高分屏、后台标签页暂停省电、支持减弱动效偏好。
 */
export function initSciFiBackground(canvasId = 'scifiBgCanvas', options = {}) {
  const canvas = document.getElementById(canvasId);
  if (!canvas || !canvas.getContext) return;

  const mode = options.mode === 'login' ? 'login' : 'app';
  const intensity = mode === 'login' ? 1.0 : 0.66;
  const interactive = mode === 'login';
  const reducedMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  const ctx = canvas.getContext('2d');
  let width = 0;
  let height = 0;
  let rafId = 0;

  const mouse = { x: -9999, y: -9999, active: false };

  function makeNodes(count) {
    const palette = ['#14B8A6', '#0EA5E9', '#1677FF'];
    return Array.from({ length: count }, (_, i) => ({
      x: Math.random(),
      y: Math.random(),
      vx: (Math.random() - 0.5) * (mode === 'login' ? 0.00075 : 0.00045),
      vy: (Math.random() - 0.5) * (mode === 'login' ? 0.00075 : 0.00045),
      r: 2.0 + Math.random() * 2.4,
      color: palette[i % palette.length],
      phase: Math.random() * Math.PI * 2
    }));
  }

  function makeStreams(count) {
    return Array.from({ length: count }, () => ({
      x: Math.random(),
      y: Math.random(),
      len: 0.07 + Math.random() * 0.13,
      speed: (mode === 'login' ? 0.0019 : 0.0012) + Math.random() * 0.0018,
      teal: Math.random() > 0.45
    }));
  }

  const nodeCount = mode === 'login' ? 48 : 34;
  const streamCount = mode === 'login' ? 24 : 16;
  const nodes = makeNodes(nodeCount);
  const streams = makeStreams(streamCount);

  function resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    width = window.innerWidth;
    height = window.innerHeight;
    canvas.width = Math.max(1, Math.floor(width * dpr));
    canvas.height = Math.max(1, Math.floor(height * dpr));
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function drawAmbientGlows() {
    const g1 = ctx.createRadialGradient(width * 0.12, height * 0.16, 0, width * 0.12, height * 0.16, Math.max(width, height) * 0.46);
    g1.addColorStop(0, `rgba(56, 189, 248, ${0.26 * intensity})`);
    g1.addColorStop(1, 'rgba(56, 189, 248, 0)');
    ctx.fillStyle = g1;
    ctx.fillRect(0, 0, width, height);

    const g2 = ctx.createRadialGradient(width * 0.88, height * 0.84, 0, width * 0.88, height * 0.84, Math.max(width, height) * 0.48);
    g2.addColorStop(0, `rgba(45, 212, 191, ${0.24 * intensity})`);
    g2.addColorStop(1, 'rgba(45, 212, 191, 0)');
    ctx.fillStyle = g2;
    ctx.fillRect(0, 0, width, height);

    const g3 = ctx.createRadialGradient(width * 0.82, height * 0.14, 0, width * 0.82, height * 0.14, Math.max(width, height) * 0.34);
    g3.addColorStop(0, `rgba(99, 102, 241, ${0.12 * intensity})`);
    g3.addColorStop(1, 'rgba(99, 102, 241, 0)');
    ctx.fillStyle = g3;
    ctx.fillRect(0, 0, width, height);
  }

  function drawHolographicRings(t) {
    const minDim = Math.min(width, height);
    const hubs = [
      { cx: width * 0.11, cy: height * 0.18, r: Math.max(120, minDim * 0.25), dir: 1 },
      { cx: width * 0.90, cy: height * 0.84, r: Math.max(150, minDim * 0.30), dir: -1 }
    ];

    for (const hub of hubs) {
      ctx.save();
      ctx.translate(hub.cx, hub.cy);

      // Outer dashed telemetry ring
      ctx.save();
      ctx.rotate(t * 0.14 * hub.dir);
      ctx.strokeStyle = `rgba(14, 165, 233, ${0.30 * intensity})`;
      ctx.lineWidth = 1.4;
      ctx.setLineDash([16, 10, 4, 10]);
      ctx.beginPath();
      ctx.arc(0, 0, hub.r, 0, Math.PI * 2);
      ctx.stroke();
      ctx.restore();

      // Middle counter-rotating energy arcs + orbiting luminous beacon
      ctx.save();
      ctx.rotate(-t * 0.28 * hub.dir);
      ctx.strokeStyle = `rgba(20, 184, 166, ${0.42 * intensity})`;
      ctx.lineWidth = 2.2;
      ctx.setLineDash([42, 28]);
      ctx.beginPath();
      ctx.arc(0, 0, hub.r * 0.68, 0, Math.PI * 2);
      ctx.stroke();
      ctx.setLineDash([]);

      const bx = hub.r * 0.68;
      ctx.fillStyle = `rgba(22, 119, 255, ${0.82 * intensity})`;
      ctx.beginPath();
      ctx.arc(bx, 0, 4, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = `rgba(56, 189, 248, ${0.26 * intensity})`;
      ctx.beginPath();
      ctx.arc(bx, 0, 13, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      // Inner precision tick ring
      ctx.save();
      ctx.rotate(t * 0.05 * hub.dir);
      ctx.strokeStyle = `rgba(22, 119, 255, ${0.22 * intensity})`;
      ctx.lineWidth = 1;
      for (let k = 0; k < 36; k++) {
        const ang = (k / 36) * Math.PI * 2;
        const r1 = hub.r * 0.83;
        const r2 = hub.r * (k % 3 === 0 ? 0.91 : 0.87);
        ctx.beginPath();
        ctx.moveTo(Math.cos(ang) * r1, Math.sin(ang) * r1);
        ctx.lineTo(Math.cos(ang) * r2, Math.sin(ang) * r2);
        ctx.stroke();
      }
      ctx.restore();

      ctx.restore();
    }
  }

  function drawDataStreams(advance) {
    for (const s of streams) {
      if (advance) {
        s.y -= s.speed;
        if (s.y + s.len < -0.02) {
          s.y = 1.05;
          s.x = Math.random();
        }
      }
      const x = s.x * width;
      const y1 = s.y * height;
      const y2 = (s.y + s.len) * height;
      const rgb = s.teal ? '20, 184, 166' : '14, 165, 233';
      const grad = ctx.createLinearGradient(x, y1, x, y2);
      grad.addColorStop(0, `rgba(${rgb}, ${0.52 * intensity})`);
      grad.addColorStop(0.5, `rgba(${rgb}, ${0.20 * intensity})`);
      grad.addColorStop(1, `rgba(${rgb}, 0)`);
      ctx.strokeStyle = grad;
      ctx.lineWidth = 1.6;
      ctx.beginPath();
      ctx.moveTo(x, y1);
      ctx.lineTo(x, y2);
      ctx.stroke();

      // Tiny luminous head dot
      ctx.fillStyle = `rgba(${rgb}, ${0.72 * intensity})`;
      ctx.beginPath();
      ctx.arc(x, y1, 1.8, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  function drawNeuralNetwork(t, advance) {
    const maxDist = Math.min(210, Math.max(135, Math.min(width, height) * 0.24));

    if (advance) {
      for (const n of nodes) {
        n.x += n.vx;
        n.y += n.vy;
        if (n.x < 0.01 || n.x > 0.99) n.vx *= -1;
        if (n.y < 0.01 || n.y > 0.99) n.vy *= -1;
      }
    }

    for (let i = 0; i < nodes.length; i++) {
      const a = nodes[i];
      const ax = a.x * width;
      const ay = a.y * height;

      for (let j = i + 1; j < nodes.length; j++) {
        const b = nodes[j];
        const bx = b.x * width;
        const by = b.y * height;
        const dist = Math.hypot(ax - bx, ay - by);
        if (dist < maxDist) {
          const alpha = (1 - dist / maxDist) * 0.36 * intensity;
          ctx.strokeStyle = `rgba(14, 165, 233, ${alpha})`;
          ctx.lineWidth = 1;
          ctx.beginPath();
          ctx.moveTo(ax, ay);
          ctx.lineTo(bx, by);
          ctx.stroke();

          // Traveling glowing data packet along selected neural links
          if ((i + j) % 4 === 0) {
            const p = (t * 0.42 + i * 0.19 + j * 0.13) % 1;
            const px = ax + (bx - ax) * p;
            const py = ay + (by - ay) * p;
            ctx.fillStyle = `rgba(20, 184, 166, ${0.84 * intensity})`;
            ctx.beginPath();
            ctx.arc(px, py, 2.2, 0, Math.PI * 2);
            ctx.fill();
            ctx.fillStyle = `rgba(56, 189, 248, ${0.28 * intensity})`;
            ctx.beginPath();
            ctx.arc(px, py, 6, 0, Math.PI * 2);
            ctx.fill();
          }
        }
      }

      // Interactive cursor connection lines on login page
      if (interactive && mouse.active) {
        const md = Math.hypot(ax - mouse.x, ay - mouse.y);
        if (md < 180) {
          ctx.strokeStyle = `rgba(22, 119, 255, ${(1 - md / 180) * 0.52})`;
          ctx.lineWidth = 1.25;
          ctx.beginPath();
          ctx.moveTo(ax, ay);
          ctx.lineTo(mouse.x, mouse.y);
          ctx.stroke();
        }
      }
    }

    for (const n of nodes) {
      const x = n.x * width;
      const y = n.y * height;
      const pulse = 1 + 0.22 * Math.sin(t * 2.2 + n.phase);
      ctx.fillStyle = n.color;
      ctx.globalAlpha = 0.68 * intensity;
      ctx.beginPath();
      ctx.arc(x, y, n.r * pulse, 0, Math.PI * 2);
      ctx.fill();
      ctx.globalAlpha = 0.16 * intensity;
      ctx.beginPath();
      ctx.arc(x, y, n.r * 3.2 * pulse, 0, Math.PI * 2);
      ctx.fill();
    }
    ctx.globalAlpha = 1;
  }

  function renderFrame(now, advance) {
    const t = now * 0.001;
    ctx.clearRect(0, 0, width, height);
    drawAmbientGlows();
    drawHolographicRings(t);
    drawDataStreams(advance);
    drawNeuralNetwork(t, advance);
  }

  function loop(now) {
    if (!document.hidden) {
      renderFrame(now, true);
    }
    rafId = window.requestAnimationFrame(loop);
  }

  resize();
  window.addEventListener('resize', resize, { passive: true });

  if (interactive) {
    window.addEventListener('mousemove', (e) => {
      mouse.x = e.clientX;
      mouse.y = e.clientY;
      mouse.active = true;
    }, { passive: true });
    window.addEventListener('mouseleave', () => {
      mouse.active = false;
    }, { passive: true });
  }

  if (reducedMotion) {
    renderFrame(performance.now(), false);
  } else {
    rafId = window.requestAnimationFrame(loop);
  }

  return () => {
    if (rafId) window.cancelAnimationFrame(rafId);
  };
}
