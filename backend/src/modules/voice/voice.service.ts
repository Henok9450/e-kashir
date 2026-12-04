import { Injectable, Logger } from '@nestjs/common';
import * as fs from 'fs';
import * as path from 'path';
import * as crypto from 'crypto';

@Injectable()
export class VoiceService {
  private readonly logger = new Logger(VoiceService.name);
  private readonly cacheDir: string;

  constructor() {
    this.cacheDir = path.resolve(process.cwd(), 'voice_cache');
    if (!fs.existsSync(this.cacheDir)) {
      try {
        fs.mkdirSync(this.cacheDir, { recursive: true });
      } catch (err) {
        this.logger.error('Failed to create voice_cache dir', err);
      }
    }
  }

  async synthesize(lang: string, text: string): Promise<{ buffer: Buffer; contentType: string }> {
    const cleanLang = (lang || 'EN').toUpperCase().trim();
    const cleanText = (text || '').trim();

    if (!cleanText) {
      throw new Error('Text parameter is required for voice synthesis');
    }

    const hash = crypto.createHash('md5').update(`${cleanLang}:${cleanText}`).digest('hex');
    const ext = cleanLang === 'OM' ? 'wav' : 'mp3';
    const contentType = cleanLang === 'OM' ? 'audio/x-wav' : 'audio/mpeg';
    const cachedFilePath = path.join(this.cacheDir, `${hash}.${ext}`);

    // Return from disk cache if exists
    if (fs.existsSync(cachedFilePath)) {
      try {
        const buffer = fs.readFileSync(cachedFilePath);
        return { buffer, contentType };
      } catch (err) {
        this.logger.warn(`Failed to read cached voice file: ${cachedFilePath}`, err);
      }
    }

    // Synthesize fresh audio
    let audioBuffer: Buffer;
    if (cleanLang === 'AM') {
      audioBuffer = await this.synthesizeAmharic(cleanText);
    } else if (cleanLang === 'OM') {
      audioBuffer = await this.synthesizeOromo(cleanText);
    } else {
      audioBuffer = await this.synthesizeEnglish(cleanText);
    }

    // Save to disk cache
    try {
      fs.writeFileSync(cachedFilePath, audioBuffer);
    } catch (err) {
      this.logger.warn(`Failed to save voice cache file: ${cachedFilePath}`, err);
    }

    return { buffer: audioBuffer, contentType };
  }

  private async synthesizeAmharic(text: string): Promise<Buffer> {
    const url = `https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=am&q=${encodeURIComponent(text)}`;
    const res = await fetch(url, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
      },
    });

    if (!res.ok) {
      throw new Error(`Amharic native TTS provider failed with HTTP ${res.status}`);
    }

    const ab = await res.arrayBuffer();
    return Buffer.from(ab);
  }

  private formatOromoNumbers(text: string): string {
    const numMap: { [key: string]: string } = {
      '1': 'tokko', '2': 'lama', '3': 'sadii', '4': 'afur', '5': 'shan',
      '6': 'ja\'a', '7': 'torba', '8': 'saddeet', '9': 'sagal', '10': 'kudhan',
      '11': 'kudha tokko', '12': 'kudha lama', '13': 'kudha sadii', '14': 'kudha afur', '15': 'kudha shan',
      '16': 'kudha ja\'a', '17': 'kudha torba', '18': 'kudha saddeet', '19': 'kudha sagal', '20': 'digdama',
      '25': 'digdama shan', '30': 'soddoma', '35': 'soddoma shan', '40': 'afurtama', '45': 'afurtama shan',
      '50': 'shantama', '60': 'jaatama', '70': 'torbaatama', '75': 'torbaatama shan', '80': 'saddeettama',
      '90': 'sagaltama', '100': 'dhibba tokko', '150': 'dhibba tokkoofi shantama', '200': 'dhibba lama',
      '250': 'dhibba lamaafi shantama', '300': 'dhibba sadii', '500': 'dhibba shan', '750': 'dhibba torbaafi shantama',
      '1000': 'kuma tokko'
    };

    return text.replace(/\b\d+\b/g, (match) => {
      return numMap[match] || match;
    });
  }

  private async synthesizeOromo(text: string): Promise<Buffer> {
    const formattedText = this.formatOromoNumbers(text);
    const res1 = await fetch('https://dpc-mmstts.hf.space/run/predict', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ data: [formattedText, 'Oromo (orm)'] }),
    });

    if (!res1.ok) {
      throw new Error(`Afaan Oromo native TTS provider failed with HTTP ${res1.status}`);
    }

    const json = await res1.json();
    if (!json.data || !json.data[0] || !json.data[0].name) {
      throw new Error('Afaan Oromo native TTS returned invalid payload');
    }

    const fileUrl = `https://dpc-mmstts.hf.space/file=${json.data[0].name}`;
    const res2 = await fetch(fileUrl);
    if (!res2.ok) {
      throw new Error(`Failed to retrieve generated Oromo audio with HTTP ${res2.status}`);
    }

    const ab = await res2.arrayBuffer();
    return Buffer.from(ab);
  }

  private async synthesizeEnglish(text: string): Promise<Buffer> {
    const url = `https://translate.google.com/translate_tts?ie=UTF-8&client=tw-ob&tl=en&q=${encodeURIComponent(text)}`;
    const res = await fetch(url, {
      headers: {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
      },
    });

    if (!res.ok) {
      throw new Error(`English TTS provider failed with HTTP ${res.status}`);
    }

    const ab = await res.arrayBuffer();
    return Buffer.from(ab);
  }
}
