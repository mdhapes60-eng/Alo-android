// Dhaka Map Layout: 30x30 grid
// 0: Road, 1: Modern Building, 2: Rickshaw/CNG, 3: Cycle, 4: Mosque, 5: Madrasa, 6: Studio, 7: Shop
const CELL_SIZE = 40;
const WORLD_SIZE = 30;

const layout = [];
for (let y = 0; y < WORLD_SIZE; y++) {
  for (let x = 0; x < WORLD_SIZE; x++) {
    if (x === 0 || y === 0 || x === WORLD_SIZE - 1 || y === WORLD_SIZE - 1) {
      layout.push(1); // Boundary building
    } else if (x % 6 === 0 || y % 6 === 0) {
      layout.push(0); // Roads network
    } else {
      // Interior lots with specific Dhaka structures
      const val = (x * 7 + y * 13) % 20;
      if (val === 1) layout.push(4); // Mosque
      else if (val === 2) layout.push(5); // Madrasa
      else if (val === 3) layout.push(6); // Studio
      else if (val === 4 || val === 5) layout.push(7); // Shops / Dokan
      else if (val === 6) layout.push(2); // Rickshaw standing
      else if (val === 7) layout.push(3); // Cycle
      else layout.push(1); // Commercial/Residential building
    }
  }
}

// Ensure spawn area is clear road
for (let y = 13; y <= 16; y++) {
  for (let x = 13; x <= 16; x++) {
    layout[y * WORLD_SIZE + x] = 0;
  }
}

function getCell(x, y) {
  if (x < 0 || y < 0 || x >= WORLD_SIZE || y >= WORLD_SIZE) return 1;
  return layout[y * WORLD_SIZE + x];
}

globalThis.WORLD = { CELL_SIZE, WORLD_SIZE, getCell };
