export interface ProductSizeGuide {
  title: string;
  caption: string;
  measurements: [string, string];
  rows: ReadonlyArray<{ size: string; measurements: [string, string] }>;
}

export const PRODUCT_SIZE_GUIDES: ReadonlyMap<string, ProductSizeGuide> = new Map([
  ['CLOTHING', {
    title: 'Hướng dẫn chọn size trang phục',
    caption: 'Bảng đối chiếu size trang phục theo chiều cao và cân nặng',
    measurements: ['Chiều cao (cm)', 'Cân nặng (kg)'],
    rows: [
      { size: 'S', measurements: ['150–160', '40–45'] },
      { size: 'M', measurements: ['161–167', '50–60'] },
      { size: 'L', measurements: ['168–173', '60–70'] },
      { size: 'XL', measurements: ['174–179', '70–80'] },
      { size: 'XXL', measurements: ['180–185', '80–90'] }
    ]
  }],
  ['SHOES', {
    title: 'Hướng dẫn chọn size giày',
    caption: 'Bảng đối chiếu kích cỡ giày và số đo bàn chân',
    measurements: ['Chiều dài (cm)', 'Chiều rộng (cm)'],
    rows: [
      { size: '38', measurements: ['24', '9'] },
      { size: '39', measurements: ['24,5', '9,5'] },
      { size: '40', measurements: ['25', '9,5–10'] },
      { size: '41', measurements: ['26', '10'] },
      { size: '42', measurements: ['26,5', '10–10,5'] },
      { size: '43', measurements: ['27', '10,5'] },
      { size: '44', measurements: ['27,5', '10,5–11'] }
    ]
  }]
]);
