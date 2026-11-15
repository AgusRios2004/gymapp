/** Un producto tiene stock bajo cuando le quedan esta cantidad de unidades o menos (spec 0017). */
export const LOW_STOCK_THRESHOLD = 5;

export const isLowStock = (stock: number): boolean => stock <= LOW_STOCK_THRESHOLD;
